package com.wallet.payflow.service;

import com.wallet.payflow.dto.request.CreateWalletRequest;
import com.wallet.payflow.dto.response.BalanceResponse;
import com.wallet.payflow.dto.response.WalletResponse;

import java.util.UUID;

public interface WalletService {
    WalletResponse createWallet(UUID userId, CreateWalletRequest request);
    BalanceResponse getBalance(UUID walletId, UUID requestingUserId);
    WalletResponse getMyWallet(UUID userId);
    WalletResponse getWalletByEmail(String email);
}
