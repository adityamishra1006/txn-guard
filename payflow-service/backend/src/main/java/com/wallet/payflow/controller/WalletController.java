package com.wallet.payflow.controller;

import com.wallet.payflow.dto.request.CreateWalletRequest;
import com.wallet.payflow.dto.response.BalanceResponse;
import com.wallet.payflow.dto.response.WalletResponse;
import com.wallet.payflow.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.Authenticator;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
public class WalletController {
    private final WalletService walletService;

    @PostMapping
    public ResponseEntity<WalletResponse> createWallet(@Valid @RequestBody CreateWalletRequest request, Authentication authentication){
        UUID userId = (UUID) authentication.getPrincipal();
        WalletResponse response = walletService.createWallet(userId, request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/{walletId}/balance")
    public ResponseEntity<BalanceResponse> getBalance(@PathVariable UUID walletId, Authentication authentication){
        UUID userId = (UUID) authentication.getPrincipal();
        BalanceResponse response = walletService.getBalance(walletId, userId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
    public ResponseEntity<WalletResponse> getMyWallet(Authentication authentication){
        UUID userId = (UUID) authentication.getPrincipal();
        WalletResponse response = walletService.getMyWallet(userId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/lookup")
    public ResponseEntity<WalletResponse> lookupWalletByEmail(@RequestParam String email){
        WalletResponse response = walletService.getWalletByEmail(email);
        return ResponseEntity.ok(response);
    }
}