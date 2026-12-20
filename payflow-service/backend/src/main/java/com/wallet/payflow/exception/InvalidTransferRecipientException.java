package com.wallet.payflow.exception;

import java.util.UUID;

public class InvalidTransferRecipientException extends RuntimeException {
    public InvalidTransferRecipientException(UUID userId) {
        super("Cannot transfer to a merchant wallet via transfer endpoint: " + userId);
    }
}
