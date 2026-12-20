package com.wallet.payflow.exception;

public class SelfPaymentException extends RuntimeException {
    public SelfPaymentException() {
        super("Payment to self is not allowed");
    }
}
