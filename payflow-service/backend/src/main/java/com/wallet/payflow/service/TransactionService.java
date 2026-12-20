package com.wallet.payflow.service;


import com.wallet.payflow.dto.request.PayRequest;
import com.wallet.payflow.dto.request.RefundRequest;
import com.wallet.payflow.dto.request.TopUpRequest;
import com.wallet.payflow.dto.request.TransferRequest;
import com.wallet.payflow.dto.response.PagedResponse;
import com.wallet.payflow.dto.response.TransactionResponse;
import com.wallet.payflow.entity.Transaction;

import java.time.LocalDateTime;
import java.util.UUID;

public interface TransactionService {
    TransactionResponse topUp(TopUpRequest request, String idempotencyKey, UUID requestingUserId);
    TransactionResponse transfer(TransferRequest request, String idempotencyKey, UUID requestingUserId);
    TransactionResponse pay(PayRequest request, String idempotencyKey, UUID requestingUserId);
    TransactionResponse refund(UUID transactionId, RefundRequest request, UUID requestingUserId, String idempotencyKey);
    PagedResponse<TransactionResponse> getHistory(UUID walletId, Transaction.Type type, Transaction.Status status, LocalDateTime from, LocalDateTime to, int page, int size);
}
