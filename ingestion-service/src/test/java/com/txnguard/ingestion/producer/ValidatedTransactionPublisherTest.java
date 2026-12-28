package com.txnguard.ingestion.producer;

import com.txnguard.ingestion.model.Transaction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ValidatedTransactionPublisherTest {

    private static final String TOPIC = "transactions.validated";

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private ValidatedTransactionPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new ValidatedTransactionPublisher(
                kafkaTemplate,
                objectMapper
        );

        ReflectionTestUtils.setField(
                publisher,
                "validatedTopic",
                TOPIC
        );
    }

    @AfterEach
    void clearInterruptFlag() {
        Thread.interrupted();
    }

    private Transaction createTransaction() {
        return new Transaction(
                UUID.randomUUID(),
                Instant.parse("2026-12-28T10:00:00Z"),
                "TRANSFER",
                "UPI",
                new BigDecimal("2500.00"),
                "INR",
                "acc-1001",
                "acc-2001",
                "IN",
                "IN",
                new BigDecimal("10000.00"),
                new BigDecimal("7500.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("7500.00"),
                "1.0"
        );
    }

    @Test
    void shouldPublishValidatedTransactionSuccessfully() throws Exception {
        Transaction transaction = createTransaction();

        SendResult<String, String> sendResult = mock(SendResult.class);

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(transaction.getSourceAccountId()),
                anyString()
        )).thenReturn(CompletableFuture.completedFuture(sendResult));

        assertDoesNotThrow(() -> publisher.publish(transaction));

        verify(kafkaTemplate).send(
                TOPIC,
                transaction.getSourceAccountId(),
                objectMapper.writeValueAsString(transaction)
        );
    }

    @Test
    void shouldThrowRuntimeExceptionWhenKafkaPublishingFails() {
        Transaction transaction = createTransaction();

        CompletableFuture<SendResult<String, String>> failedFuture =
                new CompletableFuture<>();

        failedFuture.completeExceptionally(
                new IllegalStateException("Kafka broker unavailable")
        );

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(transaction.getSourceAccountId()),
                anyString()
        )).thenReturn(failedFuture);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> publisher.publish(transaction)
        );

        assertEquals(
                "Failed to publish validated transaction",
                exception.getMessage()
        );

        assertInstanceOf(
                ExecutionException.class,
                exception.getCause()
        );
    }

    @Test
    void shouldRestoreInterruptFlagWhenPublishingIsInterrupted()
            throws Exception {

        Transaction transaction = createTransaction();

        @SuppressWarnings("unchecked")
        CompletableFuture<SendResult<String, String>> sendFuture =
                mock(CompletableFuture.class);

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(transaction.getSourceAccountId()),
                anyString()
        )).thenReturn(sendFuture);

        when(sendFuture.get()).thenThrow(
                new InterruptedException("Publishing interrupted")
        );

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> publisher.publish(transaction)
        );

        assertEquals(
                "Validated transaction publishing was interrupted",
                exception.getMessage()
        );

        assertTrue(Thread.currentThread().isInterrupted());
    }
}
