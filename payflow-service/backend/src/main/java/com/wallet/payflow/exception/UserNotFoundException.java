package com.wallet.payflow.exception;

import java.util.UUID;

public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException(UUID userID) {
        super("User not found: " + userID);
    }

    public UserNotFoundException(String email) {
        super("User not found: " + email);
    }
}
