package com.wallet.payflow.exception;

public class DuplicateIdempotencyKeyException extends RuntimeException {
    public DuplicateIdempotencyKeyException(String key) {
        super("Idempotency key already used with a different payload: " + key);
    }
}
