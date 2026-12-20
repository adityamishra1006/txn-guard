package com.wallet.payflow.exception;

public class RefundAmountExceedsException extends RuntimeException {
    public RefundAmountExceedsException() {
        super("Refund amount exceeds the refundable balance of the original transaction");
    }
}
