package com.txnguard.ingestion.consumer;

import com.txnguard.ingestion.metrics.IngestionMetrics;
import com.txnguard.ingestion.model.DlqErrorEvent;
import com.txnguard.ingestion.model.Transaction;
import com.txnguard.ingestion.producer.DlqPublisher;
import com.txnguard.ingestion.producer.ValidatedTransactionPublisher;
import com.txnguard.ingestion.service.ReservationResult;
import com.txnguard.ingestion.service.TransactionDeduplicationService;
import com.txnguard.ingestion.validation.TransactionSchemaValidator;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.Acknowledgment;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
    private TransactionSchemaValidator schemaValidator;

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
                schemaValidator,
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

        // These tests focus on consumer processing, not schema rules.
        when(schemaValidator.validate(anyString()))
                .thenReturn(List.of());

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

        verifyNoInteractions(validatedPublisher, dlqPublisher);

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

        verifyNoInteractions(validatedPublisher, dlqPublisher);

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

        verifyNoInteractions(validatedPublisher, dlqPublisher);

        verify(deduplicationService, never())
                .markCompleted(anyString(), anyString());

        verify(deduplicationService, never())
                .releaseReservation(anyString(), anyString());

        verify(acknowledgment).acknowledge();

        verify(acknowledgment, never())
                .nack(any(Duration.class));
    }

    @Test
    void shouldPreserveTxnIdWhenSchemaValidationFails()
            throws Exception {

        String txnId = UUID.randomUUID().toString();

        String invalidTransaction = """
            {
              "txnId": "%s",
              "channel": "INVALID_CHANNEL"
            }
            """.formatted(txnId);

        // Simulate schema validation failure.
        when(schemaValidator.validate(invalidTransaction))
                .thenReturn(List.of("Unsupported channel"));

        // Simulate successful reservation.
        when(deduplicationService.reserve(
                "transactions.raw:0:100"
        )).thenReturn(ReservationResult.reserved("test-token"));

        // IMPORTANT: Simulate successful completion.
        // Without this, Mockito returns false by default,
        // causing the consumer to call nack().
        when(deduplicationService.markCompleted(
                "transactions.raw:0:100",
                "test-token"
        )).thenReturn(true);

        // Process the invalid transaction.
        consumer.consume(
                invalidTransaction,
                "transactions.raw",
                0,
                100L,
                acknowledgment
        );

        // Capture the DLQ event.
        ArgumentCaptor<DlqErrorEvent> eventCaptor =
                ArgumentCaptor.forClass(DlqErrorEvent.class);

        verify(dlqPublisher).publish(eventCaptor.capture());

        DlqErrorEvent capturedEvent = eventCaptor.getValue();

        // Verify DLQ event details.
        assertEquals(
                "INVALID_TRANSACTION",
                capturedEvent.getCode()
        );

        assertEquals(
                txnId,
                capturedEvent.getTxnId()
        );

        assertEquals(
                "Unsupported channel",
                capturedEvent.getMessage()
        );

        // Verify idempotency completion.
        verify(deduplicationService)
                .markCompleted(
                        "transactions.raw:0:100",
                        "test-token"
                );

        // Verify Kafka acknowledgement.
        verify(acknowledgment).acknowledge();

        // Verify no validated transaction was published.
        verifyNoInteractions(validatedPublisher);

        // Verify rejected transaction metric.
        assertEquals(1.0, metricCount("rejected"));
    }


    @Test
    void shouldPublishMarkCompletedAndAcknowledgeSuccessfulTransaction()
            throws Exception {

        Transaction transaction = createValidTransaction();
        String txnId = transaction.getTxnId().toString();

        when(deduplicationService.reserve(txnId))
                .thenReturn(ReservationResult.reserved("test-token"));

        when(deduplicationService.markCompleted(txnId, "test-token"))
                .thenReturn(true);

        consumeTransaction(transaction);

        InOrder inOrder = inOrder(
                validatedPublisher,
                deduplicationService,
                acknowledgment
        );

        inOrder.verify(validatedPublisher).publish(any(Transaction.class));
        inOrder.verify(deduplicationService)
                .markCompleted(txnId, "test-token");
        inOrder.verify(acknowledgment).acknowledge();

        verify(acknowledgment, never()).nack(any(Duration.class));
    }

    @Test
    void shouldRetryWhenRedisCompletionReturnsFalse()
            throws Exception {

        Transaction transaction = createValidTransaction();
        String txnId = transaction.getTxnId().toString();

        when(deduplicationService.reserve(txnId))
                .thenReturn(ReservationResult.reserved("test-token"));

        when(deduplicationService.markCompleted(txnId, "test-token"))
                .thenReturn(false);

        when(deduplicationService.releaseReservation(txnId, "test-token"))
                .thenReturn(true);

        consumeTransaction(transaction);

        verify(validatedPublisher).publish(any(Transaction.class));
        verify(deduplicationService)
                .markCompleted(txnId, "test-token");

        verify(deduplicationService)
                .releaseReservation(txnId, "test-token");

        verify(acknowledgment).nack(Duration.ofSeconds(5));
        verify(acknowledgment, never()).acknowledge();

        assertEquals(1.0, metricCount("retried"));
    }

    @Test
    void shouldReleaseReservationAndRetryWhenRedisCompletionThrows()
            throws Exception {

        Transaction transaction = createValidTransaction();
        String txnId = transaction.getTxnId().toString();

        when(deduplicationService.reserve(txnId))
                .thenReturn(ReservationResult.reserved("test-token"));

        when(deduplicationService.markCompleted(txnId, "test-token"))
                .thenThrow(new IllegalStateException("Redis unavailable"));

        when(deduplicationService.releaseReservation(txnId, "test-token"))
                .thenReturn(true);

        consumeTransaction(transaction);

        verify(validatedPublisher).publish(any(Transaction.class));

        verify(deduplicationService)
                .releaseReservation(txnId, "test-token");

        verify(acknowledgment).nack(Duration.ofSeconds(5));
        verify(acknowledgment, never()).acknowledge();

        assertEquals(1.0, metricCount("retried"));
    }

    @Test
    void shouldRetryEvenWhenReservationReleaseFails()
            throws Exception {

        Transaction transaction = createValidTransaction();
        String txnId = transaction.getTxnId().toString();

        when(deduplicationService.reserve(txnId))
                .thenReturn(ReservationResult.reserved("test-token"));

        doThrow(new IllegalStateException("Kafka unavailable"))
                .when(validatedPublisher)
                .publish(any(Transaction.class));

        when(deduplicationService.releaseReservation(txnId, "test-token"))
                .thenThrow(new IllegalStateException("Redis unavailable"));

        consumeTransaction(transaction);

        verify(validatedPublisher).publish(any(Transaction.class));

        verify(deduplicationService)
                .releaseReservation(txnId, "test-token");

        verify(acknowledgment).nack(Duration.ofSeconds(5));
        verify(acknowledgment, never()).acknowledge();

        assertEquals(1.0, metricCount("retried"));
    }

}
