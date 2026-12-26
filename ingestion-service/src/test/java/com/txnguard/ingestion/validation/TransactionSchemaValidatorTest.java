package com.txnguard.ingestion.validation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionSchemaValidatorTest {

    private TransactionSchemaValidator schemaValidator;

    private static final String VALID_TRANSACTION = """
            {
              "txnId": "550e8400-e29b-41d4-a716-446655440000",
              "timestamp": "2026-12-26T10:30:00Z",
              "type": "PAYMENT",
              "channel": "UPI",
              "amount": 1500.50,
              "currency": "INR",
              "sourceAccountId": "ACC-1001",
              "destAccountId": "ACC-1002",
              "sourceCountry": "IN",
              "destCountry": "IN",
              "sourceBalanceBefore": 10000.00,
              "sourceBalanceAfter": 8499.50,
              "destBalanceBefore": 2000.00,
              "destBalanceAfter": 3500.50,
              "schemaVersion": "1.0"
            }
            """;

    @BeforeEach
    void setUp() {
        schemaValidator = new TransactionSchemaValidator();
    }

    @Test
    void shouldAcceptValidTransaction() {
        List<String> errors = schemaValidator.validate(VALID_TRANSACTION);

        assertTrue(errors.isEmpty(), "Valid transaction should pass schema validation");
    }

    @Test
    void shouldRejectTransactionWithMissingRequiredField() {
        String invalidTransaction = VALID_TRANSACTION.replace(
                "\"schemaVersion\": \"1.0\"",
                "\"unexpectedField\": \"1.0\""
        );

        List<String> errors = schemaValidator.validate(invalidTransaction);

        assertFalse(errors.isEmpty(), "Missing required field should be rejected");
    }

    @Test
    void shouldRejectInvalidTransactionChannel() {
        String invalidTransaction = VALID_TRANSACTION.replace(
                "\"channel\": \"UPI\"",
                "\"channel\": \"CRYPTO\""
        );

        List<String> errors = schemaValidator.validate(invalidTransaction);

        assertFalse(errors.isEmpty(), "Unsupported channel should be rejected");
    }

    @Test
    void shouldRejectZeroTransactionAmount() {
        String invalidTransaction = VALID_TRANSACTION.replace(
                "\"amount\": 1500.50",
                "\"amount\": 0"
        );

        List<String> errors = schemaValidator.validate(invalidTransaction);

        assertFalse(errors.isEmpty(), "Zero transaction amount should be rejected");
    }

    @Test
    void shouldRejectInvalidCurrencyFormat() {
        String invalidTransaction = VALID_TRANSACTION.replace(
                "\"currency\": \"INR\"",
                "\"currency\": \"INR1\""
        );

        List<String> errors = schemaValidator.validate(invalidTransaction);

        assertFalse(errors.isEmpty(), "Invalid currency format should be rejected");
    }

    @Test
    void shouldRejectInvalidCountryCode() {
        String invalidTransaction = VALID_TRANSACTION.replace(
                "\"sourceCountry\": \"IN\"",
                "\"sourceCountry\": \"IND\""
        );

        List<String> errors = schemaValidator.validate(invalidTransaction);

        assertFalse(errors.isEmpty(), "Invalid country code should be rejected");
    }

    @Test
    void shouldRejectInvalidTransactionUuid() {
        String invalidTransaction = VALID_TRANSACTION.replace(
                "550e8400-e29b-41d4-a716-446655440000",
                "invalid-uuid"
        );

        List<String> errors = schemaValidator.validate(invalidTransaction);

        assertFalse(errors.isEmpty(), "Invalid UUID should be rejected");
    }

    @Test
    void shouldRejectInvalidTimestampFormat() {
        String invalidTransaction = VALID_TRANSACTION.replace(
                "2026-12-26T10:30:00Z",
                "not-a-date"
        );

        List<String> errors = schemaValidator.validate(invalidTransaction);

        assertFalse(errors.isEmpty(), "Invalid timestamp should be rejected");
    }
}
