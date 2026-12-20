package com.wallet.payflow.controller;

import com.wallet.payflow.dto.request.PayRequest;
import com.wallet.payflow.dto.request.RefundRequest;
import com.wallet.payflow.dto.request.TopUpRequest;
import com.wallet.payflow.dto.request.TransferRequest;
import com.wallet.payflow.dto.response.PagedResponse;
import com.wallet.payflow.dto.response.TransactionResponse;
import com.wallet.payflow.entity.Transaction;
import com.wallet.payflow.service.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {
    private final TransactionService  transactionService;

    @PostMapping("/topup")
    public ResponseEntity<TransactionResponse> topup(@Valid @RequestBody TopUpRequest request, @RequestHeader("Idempotency-Key") String idempotencyKey, Authentication authentication){
        UUID userId = (UUID)authentication.getPrincipal();
        TransactionResponse response = transactionService.topUp(request, idempotencyKey, userId);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/transfer")
    public ResponseEntity<?> transfer(@Valid @RequestBody TransferRequest request, @RequestHeader("Idempotency-Key") String idempotencyKey, Authentication authentication){
        UUID userId = (UUID) authentication.getPrincipal();
        TransactionResponse response = transactionService.transfer(request, idempotencyKey, userId);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/pay")
    public ResponseEntity<?> pay(@Valid @RequestBody PayRequest request, @RequestHeader("Idempotency-Key") String idempotencyKey, Authentication authentication){
        UUID userId = (UUID) authentication.getPrincipal();
        TransactionResponse response = transactionService.pay(request, idempotencyKey, userId);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/{transactionId}/refund")
    public ResponseEntity<TransactionResponse> refund(@PathVariable UUID transactionId, @RequestBody(required = false) RefundRequest request, Authentication authentication, @RequestHeader("Idempotency-Key") String idempotencyKey){
        UUID userId = (UUID) authentication.getPrincipal();
        RefundRequest actualRequest = (request != null) ? request : new RefundRequest();
        TransactionResponse response = transactionService.refund(transactionId, actualRequest, userId, idempotencyKey);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<PagedResponse<TransactionResponse>> getHistory(
            @RequestParam UUID walletId,
            @RequestParam(required = false) Transaction.Type type,
            @RequestParam(required = false) Transaction.Status status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ){
        PagedResponse<TransactionResponse> response = transactionService.getHistory(walletId, type,status, from, to, page, size);
        return ResponseEntity.ok(response);
    }
}
