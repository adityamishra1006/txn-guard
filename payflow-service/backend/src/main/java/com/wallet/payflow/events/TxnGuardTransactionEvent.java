package com.wallet.payflow.events;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record TxnGuardTransactionEvent(
        UUID txnId,
        OffsetDateTime timestamp,
        String type,
        String channel,
        BigDecimal amount,
        String currency,
        String sourceAccountId,
        String destAccountId,
        String sourceCountry,
        String destCountry,
        BigDecimal sourceBalanceBefore,
        BigDecimal sourceBalanceAfter,
        BigDecimal destBalanceBefore,
        BigDecimal destBalanceAfter,
        String schemaVersion
) {}
