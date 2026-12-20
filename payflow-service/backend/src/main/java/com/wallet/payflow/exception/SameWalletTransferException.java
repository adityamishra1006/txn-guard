package com.wallet.payflow.exception;

public class SameWalletTransferException extends RuntimeException {
    public SameWalletTransferException() {
        super("Source and destination wallet cannot be the same");
    }
}
