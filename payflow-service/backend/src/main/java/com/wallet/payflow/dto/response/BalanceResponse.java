package com.wallet.payflow.dto.response;

import com.wallet.payflow.entity.Wallet;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BalanceResponse {
    private UUID walletId;
    private BigDecimal amount;
    private String currency;
    private LocalDateTime asOf;

    public static BalanceResponse fromEntity(Wallet wallet){
        return new BalanceResponse(
                wallet.getId(),
                wallet.getBalance(),
                wallet.getCurrency(),
                LocalDateTime.now()
        );
    }
}
