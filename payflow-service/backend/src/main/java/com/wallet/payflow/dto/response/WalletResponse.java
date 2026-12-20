package com.wallet.payflow.dto.response;

import com.wallet.payflow.entity.Wallet;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@AllArgsConstructor
public class WalletResponse {
    private UUID walletId;
    private UUID userId;
    private String currency;
    private BigDecimal balance;
    private LocalDateTime createdAt;

    public static WalletResponse fromEntity(Wallet wallet){
        return new WalletResponse(
                wallet.getId(),
                wallet.getUser().getId(),
                wallet.getCurrency(),
                wallet.getBalance(),
                wallet.getCreatedAt()
        );
    }
}
