package com.wallet.payflow.dto.response;

import com.wallet.payflow.entity.Transaction;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@AllArgsConstructor
public class TransactionResponse {
    private UUID transactionId;
    private String type;
    private String status;
    private BigDecimal amount;
    private String currency;
    private UUID sourceWalletId;
    private UUID destWalletId;
    private String sourceUserName;
    private String sourceUserEmail;
    private String destUserName;
    private String destUserEmail;
    private LocalDateTime createdAt;

    public static TransactionResponse fromEntity(Transaction transaction, String currency) {
        String sourceUserName = transaction.getSourceWallet() != null
                ? transaction.getSourceWallet().getUser().getName()
                : null;
        String sourceUserEmail = transaction.getSourceWallet() != null
                ? transaction.getSourceWallet().getUser().getEmail()
                : null;
        String destUserName = transaction.getDestWallet() != null
                ? transaction.getDestWallet().getUser().getName()
                : null;
        String destUserEmail = transaction.getDestWallet() != null
                ? transaction.getDestWallet().getUser().getEmail()
                : null;

        return new TransactionResponse(
                transaction.getId(),
                transaction.getType().name(),
                transaction.getStatus().name(),
                transaction.getAmount(),
                currency,
                transaction.getSourceWallet() != null ? transaction.getSourceWallet().getId() : null,
                transaction.getDestWallet() != null ? transaction.getDestWallet().getId() : null,
                sourceUserName,
                sourceUserEmail,
                destUserName,
                destUserEmail,
                transaction.getCreatedAt()
        );
    }
}
