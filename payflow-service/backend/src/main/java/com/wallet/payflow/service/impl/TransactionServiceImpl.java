package com.wallet.payflow.service.impl;

import com.wallet.payflow.dto.request.PayRequest;
import com.wallet.payflow.dto.request.RefundRequest;
import com.wallet.payflow.dto.request.TopUpRequest;
import com.wallet.payflow.dto.request.TransferRequest;
import com.wallet.payflow.dto.response.PagedResponse;
import com.wallet.payflow.dto.response.TransactionResponse;
import com.wallet.payflow.entity.*;
import com.wallet.payflow.events.TransactionEvent;
import com.wallet.payflow.events.TransactionEventProducer;
import com.wallet.payflow.events.TxnGuardTransactionEvent;
import com.wallet.payflow.exception.*;
import com.wallet.payflow.repository.*;
import com.wallet.payflow.repository.spec.TransactionSpecifications;
import com.wallet.payflow.service.IdempotencyService;
import com.wallet.payflow.service.OutboxService;
import com.wallet.payflow.service.TransactionService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.micrometer.core.instrument.Timer;

@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final WalletRepository walletRepository;
    private final UserRepository userRepository;
    private final IdempotencyService idempotencyService;
    private final CacheManager cacheManager;
    private final OutboxService outboxService;
    private final MeterRegistry meterRegistry;


    @Override
    @Transactional
    public TransactionResponse topUp(TopUpRequest request, String idempotencyKey, UUID requestingUserId) {

        Timer.Sample sample = Timer.start(meterRegistry);

        // Step 1: Idempotency Check
        //if(idempotencyKeyRepository.existsById(idempotencyKey)){
        //    throw new IllegalStateException("Duplicate request for idempotency key: " + idempotencyKey);
        //}
        try{
            Optional<TransactionResponse> cached = idempotencyService.checkExisting(idempotencyKey, request, TransactionResponse.class);
            if (cached.isPresent()) {
                return cached.get();
            }

            // Step 2: Fetch the wallet
            Wallet wallet = walletRepository.findById(request.getWalletId())
                    .orElseThrow(() -> new WalletNotFoundException(request.getWalletId()));

            //Step 2.5: Ownership Check
            if(!wallet.getUser().getId().equals(requestingUserId)){
                throw new AccessDeniedException("You can only top up you own wallet.");
            }

            //Step 3: Create the transaction record
            Transaction transaction = new Transaction();
            transaction.setDestWallet(wallet);
            transaction.setType(Transaction.Type.TOPUP);
            transaction.setStatus(Transaction.Status.SUCCESS);
            transaction.setAmount(request.getAmount());
            Transaction savedTransaction = transactionRepository.save(transaction);

            // Step 4: Create a ledger entry - CREDIT to the user's wallet
            LedgerEntry entry = new LedgerEntry();
            entry.setTransaction(savedTransaction);
            entry.setWallet(wallet);
            entry.setEntryType(LedgerEntry.EntryType.CREDIT);
            entry.setAmount(request.getAmount());
            ledgerEntryRepository.save(entry);

            //Step 5: Update the wallet balance
            wallet.setBalance(wallet.getBalance().add(request.getAmount()));
            walletRepository.save(wallet);
            evictBalanceCache(wallet.getId());

            //Step 6: Record the idempotency key
            //IdempotencyKey key = new IdempotencyKey();
            //key.setKey(idempotencyKey);
            //key.setTransaction(savedTransaction);
            //idempotencyKeyRepository.save(key);

            //return TransactionResponse.fromEntity(savedTransaction, wallet.getCurrency());

            TransactionResponse response = TransactionResponse.fromEntity(savedTransaction, wallet.getCurrency());
            idempotencyService.save(idempotencyKey, request, response);

            //eventProducer.publish(new TransactionEvent(
            //        savedTransaction.getId(), "TOPUP", wallet.getId(), request.getAmount(),
            //        "Top-up successful"
            //));

            TransactionEvent event = new TransactionEvent(
                    savedTransaction.getId(),
                    "TOPUP",
                    wallet.getId(),
                    request.getAmount(),
                    "Top-up successful"
            );

            outboxService.saveEvent(
                    "Transaction",
                    savedTransaction.getId(),
                    "TOPUP",
                    event
            );

            meterRegistry.counter(
                    "payflow.transactions",
                    "type", "TOPUP",
                    "status", "success"
            ).increment();

            return response;
        }finally {
            sample.stop(
                    Timer.builder("payflow.transaction.duration")
                            .tag("type", "TOPUP")
                            .register(meterRegistry)
            );
        }
    }

    @Override
    @Transactional
    @Retryable(
            retryFor = ObjectOptimisticLockingFailureException.class,
            maxAttempts = 3,
            backoff = @Backoff(delay = 100)
    )
    public TransactionResponse transfer(TransferRequest request, String idempotencyKey, UUID requestingUserId) {

        Timer.Sample sample = Timer.start(meterRegistry);

        //Step 1: Idempotency check
        //if(idempotencyKeyRepository.existsById(idempotencyKey)){
        //    throw new IllegalStateException("Duplicate request for idempotency key: " + idempotencyKey);
        //}

        try{
            Optional<TransactionResponse> cached = idempotencyService.checkExisting(idempotencyKey, request, TransactionResponse.class);
            if (cached.isPresent()) {
                return cached.get();
            }

            //Step 2: Reject transfer to self
            if(request.getSourceWalletId().equals(request.getDestWalletId())){
                throw new SameWalletTransferException();
            }

            //step 3: Fetch source and destination wallet
            Wallet sourceWallet = walletRepository.findById(request.getSourceWalletId()).orElseThrow(() -> new WalletNotFoundException(request.getSourceWalletId()));
            Wallet destWallet = walletRepository.findById(request.getDestWalletId()).orElseThrow(() -> new WalletNotFoundException(request.getDestWalletId()));


            // Step 4: Ownership Check
            if(!sourceWallet.getUser().getId().equals(requestingUserId)){
                throw new AccessDeniedException("You can only transfer from you own wallet.");
            }

            //step 5: check for the destination must be a regular USER, not merchant
            if(destWallet.getUser().getRole() != User.Role.USER){
                throw new InvalidTransferRecipientException(destWallet.getUser().getId());
            }

            //Step 6: Check sufficient balance
            if(sourceWallet.getBalance().compareTo(request.getAmount()) < 0){
                throw new InsufficientBalanceException();
            }

            BigDecimal sourceBalanceBefore = sourceWallet.getBalance();
            BigDecimal destBalanceBefore = destWallet.getBalance();

            //Step 7: Create a transaction
            Transaction transaction = new Transaction();
            transaction.setSourceWallet(sourceWallet);
            transaction.setDestWallet(destWallet);
            transaction.setType(Transaction.Type.TRANSFER);
            transaction.setStatus(Transaction.Status.SUCCESS);
            transaction.setAmount(request.getAmount());
            Transaction savedTransaction = transactionRepository.save(transaction);

            //Step 8: Create 2 ledger entries - like actual real world double-entry part
            LedgerEntry debitEntry = new LedgerEntry();
            debitEntry.setTransaction(savedTransaction);
            debitEntry.setWallet(sourceWallet);
            debitEntry.setEntryType(LedgerEntry.EntryType.DEBIT);
            debitEntry.setAmount(request.getAmount());
            ledgerEntryRepository.save(debitEntry);

            LedgerEntry creditEntry = new LedgerEntry();
            creditEntry.setTransaction(savedTransaction);
            creditEntry.setWallet(destWallet);
            creditEntry.setEntryType(LedgerEntry.EntryType.CREDIT);
            creditEntry.setAmount(request.getAmount());
            ledgerEntryRepository.save(creditEntry);


            //Step 9: Update both wallet balance
            sourceWallet.setBalance(sourceWallet.getBalance().subtract(request.getAmount()));
            destWallet.setBalance(destWallet.getBalance().add(request.getAmount()));
            walletRepository.save(sourceWallet);
            evictBalanceCache(sourceWallet.getId());
            walletRepository.save(destWallet);
            evictBalanceCache(destWallet.getId());

            //Step 10: Record the idempotency key
            //IdempotencyKey key = new IdempotencyKey();
            //key.setKey(idempotencyKey);
            //key.setTransaction(savedTransaction);
            //idempotencyKeyRepository.save(key);

            //return TransactionResponse.fromEntity(savedTransaction, sourceWallet.getCurrency());

            TransactionResponse response = TransactionResponse.fromEntity(savedTransaction, sourceWallet.getCurrency());
            idempotencyService.save(idempotencyKey, request, response);

            //eventProducer.publish(new TransactionEvent(
            //        savedTransaction.getId(), "TRANSFER", sourceWallet.getId(), request.getAmount(),
            //        "Transfer completed"
            //));

            TransactionEvent event = new TransactionEvent(
                    savedTransaction.getId(),
                    "TRANSFER",
                    sourceWallet.getId(),
                    request.getAmount(),
                    "Transfer completed"
            );

            outboxService.saveEvent(
                    "Transaction",
                    savedTransaction.getId(),
                    "TRANSFER",
                    event
            );

            TxnGuardTransactionEvent fraudEvent = new TxnGuardTransactionEvent(
                    savedTransaction.getId(),
                    OffsetDateTime.now(ZoneOffset.UTC),
                    "TRANSFER",
                    "WALLET",
                    request.getAmount(),
                    sourceWallet.getCurrency(),
                    sourceWallet.getId().toString(),
                    destWallet.getId().toString(),
                    "ZZ",
                    "ZZ",
                    sourceBalanceBefore,
                    sourceWallet.getBalance(),
                    destBalanceBefore,
                    destWallet.getBalance(),
                    "1.0"
            );

            outboxService.saveEvent(
                    "Transaction",
                    savedTransaction.getId(),
                    "TXNGUARD_TRANSFER",
                    fraudEvent
            );

            meterRegistry.counter(
                    "payflow.transactions",
                    "type", "TRANSFER",
                    "status", "success"
            ).increment();

            return response;
        }finally {
            sample.stop(
                    Timer.builder("payflow.transaction.duration")
                            .tag("type", "TRANSFER")
                            .register(meterRegistry)
            );
        }
    }

    @Override
    @Transactional
    @Retryable(
            retryFor = ObjectOptimisticLockingFailureException.class,
            maxAttempts = 3,
            backoff = @Backoff(delay = 100)
    )
    public TransactionResponse pay(PayRequest request, String idempotencyKey, UUID requestingUserId) {

        Timer.Sample sample = Timer.start(meterRegistry);

        try{
            //Step 1: Idempotency check
            Optional<TransactionResponse> cached = idempotencyService.checkExisting(idempotencyKey, request, TransactionResponse.class);
            if (cached.isPresent()) {
                return cached.get();
            }

            //Step 2: Fetch source wallet
            Wallet payerWallet = walletRepository.findById(request.getWalletId())
                    .orElseThrow(() -> new WalletNotFoundException(request.getWalletId()));

            //Step 2.5: Ownership Check
            if(!payerWallet.getUser().getId().equals(requestingUserId)){
                throw new AccessDeniedException("You can only pay from you own wallet.");
            }

            //Step 3: Fetch merchant user, validate merchant
            User merchantUser = userRepository.findById(request.getMerchantId())
                    .orElseThrow(() -> new UserNotFoundException(request.getMerchantId()));

            if(merchantUser.getRole() != User.Role.MERCHANT){
                throw new InvalidMerchantException(request.getMerchantId());
            }

            //Step 4: Fetch merchant's wallet
            Wallet merchantWallet = walletRepository.findByUserId(merchantUser.getId())
                    .orElseThrow(() -> new WalletNotFoundException(merchantUser.getId()));

            //Step 4.5: Prevent self-payment
            if(payerWallet.getId().equals(merchantWallet.getId())){
                throw new SelfPaymentException();
            }

            //Step 5: Check sufficient balance
            if(payerWallet.getBalance().compareTo(request.getAmount()) < 0){
                throw new InsufficientBalanceException();
            }

            //Step 6: Create the transaction record
            Transaction transaction = new Transaction();
            transaction.setSourceWallet(payerWallet);
            transaction.setDestWallet(merchantWallet);
            transaction.setType(Transaction.Type.PAYMENT);
            transaction.setStatus(Transaction.Status.SUCCESS);
            transaction.setAmount(request.getAmount());
            Transaction savedTransaction = transactionRepository.save(transaction);

            //Step 7: Double-entry ledger
            //Debit for payer and Credit for merchant
            LedgerEntry debitEntry = new LedgerEntry();
            debitEntry.setTransaction(savedTransaction);
            debitEntry.setWallet(payerWallet);
            debitEntry.setEntryType(LedgerEntry.EntryType.DEBIT);
            debitEntry.setAmount(request.getAmount());
            ledgerEntryRepository.save(debitEntry);

            LedgerEntry creditEntry = new LedgerEntry();
            creditEntry.setTransaction(savedTransaction);
            creditEntry.setWallet(merchantWallet);
            creditEntry.setEntryType(LedgerEntry.EntryType.CREDIT);
            creditEntry.setAmount(request.getAmount());
            ledgerEntryRepository.save(creditEntry);


            //Step 8: Update balance
            payerWallet.setBalance(payerWallet.getBalance().subtract(request.getAmount()));
            merchantWallet.setBalance(merchantWallet.getBalance().add(request.getAmount()));
            walletRepository.save(payerWallet);
            evictBalanceCache(payerWallet.getId());
            walletRepository.save(merchantWallet);
            evictBalanceCache(merchantWallet.getId());

            //Step 9: Idempotency key
            TransactionResponse response = TransactionResponse.fromEntity(savedTransaction, payerWallet.getCurrency());
            idempotencyService.save(idempotencyKey, request, response);

            TransactionEvent event = new TransactionEvent(
                    savedTransaction.getId(),
                    "MERCHANT_PAYMENT",
                    payerWallet.getId(),
                    request.getAmount(),
                    "Payment completed"
            );

            outboxService.saveEvent(
                    "Transaction",
                    savedTransaction.getId(),
                    "MERCHANT_PAYMENT",
                    event
            );

            meterRegistry.counter(
                    "payflow.transactions",
                    "type", "PAYMENT",
                    "status", "success"
            ).increment();

            return response;
        }finally {
            sample.stop(
                    Timer.builder("payflow.transaction.duration")
                            .tag("type", "PAYMENT")
                            .register(meterRegistry)
            );
        }
    }

    @Override
    @Transactional
    public TransactionResponse refund(UUID transactionId, RefundRequest request, UUID requestingUserId, String idempotencyKey) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try{
            //Step 1: Idempotency Check
            Optional<TransactionResponse> cached = idempotencyService.checkExisting(idempotencyKey, request, TransactionResponse.class);
            if (cached.isPresent()) {
                return cached.get();
            }

            //Step 2: Fetch original transaction
            Transaction original = transactionRepository.findById(transactionId)
                    .orElseThrow(() -> new TransactionNotFoundException(transactionId));

            //Step 3: Only PAYMENT and TRANSFER can be refunded and if transaction is SUCCESS then only refund will be processed
            if(original.getType() != Transaction.Type.PAYMENT && original.getType()!= Transaction.Type.TRANSFER){
                throw new RefundNotAllowedException("Only 'PAYMENT' or 'TRANSFER' transaction can be refunded");
            }

            if(original.getStatus() != Transaction.Status.SUCCESS){
                throw new RefundNotAllowedException("Only 'SUCCESS' transaction can be refunded");
            }

            //Step 4: Authorization - only the original recipient can initiate a refund
            Wallet recipientWallet = original.getDestWallet();
            if(!recipientWallet.getUser().getId().equals(requestingUserId)){
                throw new AccessDeniedException("Only the recipient of the original transaction can request a refund.");
            }

            //Step 5: Calculate how much has already been refunded against this transaction
            List<Transaction> existingRefunds = transactionRepository.findByOriginalTransactionId(transactionId);
            BigDecimal alreadyRefunded = existingRefunds.stream()
                    .map(Transaction::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal refundableRemaining = original.getAmount().subtract(alreadyRefunded);

            //Step 6: Determine refund amount - full if not specified, partial if specified
            BigDecimal refundAmount = (request.getAmount() != null) ? request.getAmount() : refundableRemaining;

            if(refundAmount.compareTo(refundableRemaining) > 0){
                throw new RefundAmountExceedsException();
            }

            //Step 7: Check recipient wallet has enough balance to refund back
            Wallet payerWallet = original.getSourceWallet();
            if(recipientWallet.getBalance().compareTo(refundAmount) < 0){
                throw new InsufficientBalanceException();
            }

            //Step 8: Create the refund transaction - direction is REVERSED from the original
            Transaction refundTxn = new Transaction();
            refundTxn.setSourceWallet(recipientWallet);
            refundTxn.setDestWallet(payerWallet);
            refundTxn.setOriginalTransaction(original);
            refundTxn.setType(Transaction.Type.REFUND);
            refundTxn.setStatus(Transaction.Status.SUCCESS);
            refundTxn.setAmount(refundAmount);
            Transaction savedRefund = transactionRepository.save(refundTxn);


            //Double entry ledger
            LedgerEntry debitEntry = new LedgerEntry();
            debitEntry.setTransaction(savedRefund);
            debitEntry.setWallet(recipientWallet);
            debitEntry.setEntryType(LedgerEntry.EntryType.DEBIT);
            debitEntry.setAmount(refundAmount);
            ledgerEntryRepository.save(debitEntry);

            LedgerEntry creditEntry = new LedgerEntry();
            creditEntry.setTransaction(savedRefund);
            creditEntry.setWallet(payerWallet);
            creditEntry.setEntryType(LedgerEntry.EntryType.CREDIT);
            creditEntry.setAmount(refundAmount);
            ledgerEntryRepository.save(creditEntry);

            //Step 10: Update balances
            recipientWallet.setBalance(recipientWallet.getBalance().subtract(refundAmount));
            payerWallet.setBalance(payerWallet.getBalance().add(refundAmount));
            walletRepository.save(recipientWallet);
            evictBalanceCache(recipientWallet.getId());
            walletRepository.save(payerWallet);
            evictBalanceCache(payerWallet.getId());

            //Step 11: If fully refund, mark as REVERSED
            BigDecimal totalRefundedNow = alreadyRefunded.add(refundAmount);
            if(totalRefundedNow.compareTo(original.getAmount()) == 0){
                original.setStatus(Transaction.Status.REVERSED);
                transactionRepository.save(original);
            }

            //Step 12: Record idempotency key
            TransactionResponse response = TransactionResponse.fromEntity(savedRefund,payerWallet.getCurrency());
            idempotencyService.save(idempotencyKey, request, response);

            TransactionEvent event = new TransactionEvent(
                    savedRefund.getId(),
                    "REFUND",
                    payerWallet.getId(),
                    refundAmount,
                    "Refund completed"
            );

            outboxService.saveEvent(
                    "Transaction",
                    savedRefund.getId(),
                    "REFUND",
                    event
            );

            meterRegistry.counter(
                    "payflow.transactions",
                    "type", "REFUND",
                    "status", "success"
            ).increment();

            return response;
        } finally {
            sample.stop(
                    Timer.builder("payflow.transaction.duration")
                            .tag("type", "REFUND")
                            .register(meterRegistry)
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<TransactionResponse> getHistory(
            UUID walletId,
            Transaction.Type type,
            Transaction.Status status,
            LocalDateTime from,
            LocalDateTime to,
            int page,
            int size) {

        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(walletId));

        Specification<Transaction> spec = Specification
                .where(TransactionSpecifications.involvesWallet(walletId))
                .and(TransactionSpecifications.hasType(type))
                .and(TransactionSpecifications.hasStatus(status))
                .and(TransactionSpecifications.createdAfter(from))
                .and(TransactionSpecifications.createdBefore(to));

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Transaction> transactionPage = transactionRepository.findAll(spec, pageable);

        Page<TransactionResponse> responsePage = transactionPage.map(
                txn -> TransactionResponse.fromEntity(txn, wallet.getCurrency())
        );

        return PagedResponse.from(responsePage);
    }

    private void evictBalanceCache(UUID walletId){
        Cache cache = cacheManager.getCache("walletBalance");
        if(cache != null) cache.evict(walletId);
    }
}
