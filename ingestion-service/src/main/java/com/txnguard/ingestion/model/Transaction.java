package com.txnguard.ingestion.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@AllArgsConstructor
@NoArgsConstructor
public class Transaction {

    @NotNull
    private UUID txnId;

    @NotNull
    private Instant timestamp;

    @NotBlank
    @Pattern(regexp = "PAYMENT|TRANSFER|CASH_OUT|CASH_IN|DEBIT")
    private String type;

    @NotBlank
    @Pattern(regexp = "UPI|CARD|NEFT|IMPS|ATM|WALLET")
    private String channel;

    @NotNull
    @DecimalMin(value = "0.0", inclusive = false)
    private BigDecimal amount;

    @NotBlank
    @Pattern(regexp="^[A-Z]{3}$")
    private String currency;

    @NotBlank
    private String sourceAccountId;

    @NotBlank
    private String destAccountId;

    @NotBlank
    @Pattern(regexp = "^[A-Z]{2}$")
    private String sourceCountry;

    @NotBlank
    @Pattern(regexp = "^[A-Z]{2}$")
    private String destCountry;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal sourceBalanceBefore;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal sourceBalanceAfter;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal destBalanceBefore;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal destBalanceAfter;

    @NotBlank
    private String schemaVersion;
}
