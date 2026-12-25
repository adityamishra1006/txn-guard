
package com.txnguard.ingestion.consumer;

import com.txnguard.ingestion.metrics.IngestionMetrics;
import com.txnguard.ingestion.model.Transaction;
import com.txnguard.ingestion.producer.DlqPublisher;
import com.txnguard.ingestion.producer.ValidatedTransactionPublisher;
import com.txnguard.ingestion.service.ReservationResult;
import com.txnguard.ingestion.service.TransactionDeduplicationService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.Acknowledgment;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RawTransactionConsumerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private SimpleMeterRegistry meterRegistry;

    @Mock
    private Validator validator;

    @Mock
    private DlqPublisher dlqPublisher;

    @Mock
    private ValidatedTransactionPublisher validatedPublisher;

    @Mock
    private TransactionDeduplicationService deduplicationService;

    @Mock
    private Acknowledgment acknowledgment;

    private RawTransactionConsumer consumer;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();

        consumer = new RawTransactionConsumer(
                objectMapper,
                validator,
                dlqPublisher,
                validatedPublisher,
                deduplicationService,
                new IngestionMetrics(meterRegistry)
        );
    }

    private Transaction createValidTransaction() {
        return new Transaction(
                UUID.randomUUID(),
                Instant.parse("2026-12-25T16:00:00Z"),
                "TRANSFER",
                "UPI",
                new BigDecimal("2500.00"),
                "INR",
                "acc-3001",
                "acc-4001",
                "IN",
                "IN",
                new BigDecimal("10000.00"),
                new BigDecimal("7500.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("7500.00"),
                "1.0"
        );
    }

    private void consumeTransaction(Transaction transaction)
            throws Exception {

        String message = objectMapper.writeValueAsString(transaction);

        consumer.consume(
                message,
                "transactions.raw",
                0,
                100L,
                acknowledgment
        );
    }

    private double metricCount(String outcome) {
        return meterRegistry.get("txnguard.ingestion.messages")
                .tag("outcome", outcome)
                .counter()
                .count();
    }

    @Test
    void shouldReleaseReservationAndRetryWhenPublishingFails()
            throws Exception {

        Transaction transaction = createValidTransaction();
        String txnId = transaction.getTxnId().toString();

        when(deduplicationService.reserve(txnId))
                .thenReturn(ReservationResult.reserved("test-token"));

        when(validator.validate(any(Transaction.class)))
                .thenReturn(Set.of());

        doThrow(new IllegalStateException("Simulated Kafka failure"))
                .when(validatedPublisher)
                .publish(any(Transaction.class));

        consumeTransaction(transaction);

        verify(deduplicationService)
                .releaseReservation(txnId, "test-token");

        verify(deduplicationService, never())
                .markCompleted(anyString(), anyString());

        verify(acknowledgment).nack(Duration.ofSeconds(5));

        verify(acknowledgment, never()).acknowledge();

        assertEquals(1.0, metricCount("retried"));
    }

    @Test
    void shouldRetryWhenRedisReservationFails()
            throws Exception {

        Transaction transaction = createValidTransaction();
        String txnId = transaction.getTxnId().toString();

        when(deduplicationService.reserve(txnId))
                .thenThrow(new IllegalStateException("Redis unavailable"));

        consumeTransaction(transaction);

        verifyNoInteractions(validatedPublisher, dlqPublisher, validator);

        verify(deduplicationService, never())
                .markCompleted(anyString(), anyString());

        verify(acknowledgment).nack(Duration.ofSeconds(5));

        verify(acknowledgment, never()).acknowledge();

        assertEquals(1.0, metricCount("retried"));
    }

    @Test
    void shouldRetryWhenTransactionIsAlreadyInProgress()
            throws Exception {

        Transaction transaction = createValidTransaction();
        String txnId = transaction.getTxnId().toString();

        when(deduplicationService.reserve(txnId))
                .thenReturn(ReservationResult.inProgress());

        consumeTransaction(transaction);

        verifyNoInteractions(validatedPublisher, dlqPublisher, validator);

        verify(deduplicationService, never())
                .markCompleted(anyString(), anyString());

        verify(deduplicationService, never())
                .releaseReservation(anyString(), anyString());

        verify(acknowledgment).nack(Duration.ofSeconds(5));

        verify(acknowledgment, never()).acknowledge();

        assertEquals(1.0, metricCount("in_progress"));
        assertEquals(1.0, metricCount("retried"));
    }

    @Test
    void shouldAcknowledgeAndSkipWhenTransactionIsAlreadyCompleted()
            throws Exception {

        Transaction transaction = createValidTransaction();
        String txnId = transaction.getTxnId().toString();

        when(deduplicationService.reserve(txnId))
                .thenReturn(ReservationResult.completed());

        consumeTransaction(transaction);

        verifyNoInteractions(validatedPublisher, dlqPublisher, validator);

        verify(deduplicationService, never())
                .markCompleted(anyString(), anyString());

        verify(deduplicationService, never())
                .releaseReservation(anyString(), anyString());

        verify(acknowledgment).acknowledge();

        verify(acknowledgment, never())
                .nack(any(Duration.class));
    }
}
