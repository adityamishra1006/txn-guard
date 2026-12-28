package com.txnguard.ingestion.producer;

import com.txnguard.ingestion.model.DlqErrorEvent;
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

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DlqPublisherTest {

    private static final String TOPIC = "transactions.dlq";

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private DlqPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new DlqPublisher(
                kafkaTemplate,
                objectMapper
        );

        ReflectionTestUtils.setField(
                publisher,
                "dlqTopic",
                TOPIC
        );
    }

    @AfterEach
    void clearInterruptFlag() {
        Thread.interrupted();
    }

    private DlqErrorEvent createErrorEvent() {
        return new DlqErrorEvent(
                "INVALID_TRANSACTION",
                "Transaction validation failed",
                "txn-1001",
                "2026-12-28T10:00:00Z",
                "transactions.raw",
                0,
                100L,
                "{\"txnId\":\"txn-1001\"}"
        );
    }

    @Test
    void shouldPublishDlqEventSuccessfully() throws Exception {
        DlqErrorEvent errorEvent = createErrorEvent();

        SendResult<String, String> sendResult = mock(SendResult.class);

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(errorEvent.getTxnId()),
                anyString()
        )).thenReturn(CompletableFuture.completedFuture(sendResult));

        assertDoesNotThrow(() -> publisher.publish(errorEvent));

        verify(kafkaTemplate).send(
                TOPIC,
                errorEvent.getTxnId(),
                objectMapper.writeValueAsString(errorEvent)
        );
    }

    @Test
    void shouldThrowRuntimeExceptionWhenKafkaPublishingFails() {
        DlqErrorEvent errorEvent = createErrorEvent();

        CompletableFuture<SendResult<String, String>> failedFuture =
                new CompletableFuture<>();

        failedFuture.completeExceptionally(
                new IllegalStateException("Kafka broker unavailable")
        );

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(errorEvent.getTxnId()),
                anyString()
        )).thenReturn(failedFuture);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> publisher.publish(errorEvent)
        );

        assertEquals(
                "Failed to publish message to DLQ ",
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

        DlqErrorEvent errorEvent = createErrorEvent();

        @SuppressWarnings("unchecked")
        CompletableFuture<SendResult<String, String>> sendFuture =
                mock(CompletableFuture.class);

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(errorEvent.getTxnId()),
                anyString()
        )).thenReturn(sendFuture);

        when(sendFuture.get()).thenThrow(
                new InterruptedException("Publishing interrupted")
        );

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> publisher.publish(errorEvent)
        );

        assertEquals(
                "DLQ publishing was interupted ",
                exception.getMessage()
        );

        assertTrue(Thread.currentThread().isInterrupted());
    }
}
