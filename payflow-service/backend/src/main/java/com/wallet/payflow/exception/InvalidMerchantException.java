package com.wallet.payflow.exception;

import java.util.UUID;

public class InvalidMerchantException extends RuntimeException {
    public InvalidMerchantException(UUID userId) {
        super("User is not a merchant: " + userId);
    }
}
