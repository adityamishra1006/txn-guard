package com.wallet.payflow.service.impl;

import com.wallet.payflow.dto.request.CreateWalletRequest;
import com.wallet.payflow.dto.response.BalanceResponse;
import com.wallet.payflow.dto.response.WalletResponse;
import com.wallet.payflow.entity.User;
import com.wallet.payflow.entity.Wallet;
import com.wallet.payflow.exception.UserNotFoundException;
import com.wallet.payflow.exception.WalletAlreadyExistsException;
import com.wallet.payflow.exception.WalletNotFoundException;
import com.wallet.payflow.repository.UserRepository;
import com.wallet.payflow.repository.WalletRepository;
import com.wallet.payflow.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import org.springframework.security.access.AccessDeniedException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final UserRepository userRepository;

    @Override
    public WalletResponse createWallet(UUID userId, CreateWalletRequest request) {
        User user = userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));

        if(walletRepository.findByUserId(userId).isPresent()){
            throw new WalletAlreadyExistsException(userId);
        }

        Wallet wallet = new Wallet();

        wallet.setUser(user);
        wallet.setCurrency(request.getCurrency());
        wallet.setBalance(BigDecimal.ZERO);

        Wallet savedWallet = walletRepository.save(wallet);
        return WalletResponse.fromEntity(savedWallet);
    }

    @Override
    @Cacheable(value = "walletBalance", key = "#walletId")
    public BalanceResponse getBalance(UUID walletId, UUID requestingUserId) {
        Wallet wallet = walletRepository.findById(walletId).orElseThrow(() -> new WalletAlreadyExistsException(walletId));

        if(!wallet.getUser().getId().equals(requestingUserId)){
            // TODO: switch to org.springframework.security.access.AccessDeniedException once Spring Security is added to the project
            throw new AccessDeniedException("Wallet does not belong to the authenticated user");
        }
        return BalanceResponse.fromEntity(wallet);
    }

    @Override
    public WalletResponse getMyWallet(UUID userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));

        return WalletResponse.fromEntity(wallet);
    }

    @Override
    public WalletResponse getWalletByEmail(String email) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new UserNotFoundException(email));

        Wallet wallet = walletRepository.findByUserId(user.getId()).orElseThrow(() -> new WalletNotFoundException(user.getId()));

        return WalletResponse.fromEntity(wallet);
    }
}
