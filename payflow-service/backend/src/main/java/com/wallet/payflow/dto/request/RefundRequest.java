package com.wallet.payflow.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class RefundRequest {
    // Nullable on purpose: omit for a full refund, provide for a partial refund
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal amount;


    @Size(max = 200, message = "Reason must be under 200 characters")
    private String reason;
}
