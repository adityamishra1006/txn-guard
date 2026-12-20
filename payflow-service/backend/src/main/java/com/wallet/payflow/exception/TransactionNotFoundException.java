package com.wallet.payflow.exception;

import java.util.UUID;

public class TransactionNotFoundException extends RuntimeException {
    public TransactionNotFoundException(UUID  transactionId) {
        super("Transaction with id " + transactionId + " not found");
    }
}
