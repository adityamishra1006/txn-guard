
package com.txnguard.ingestion.consumer;

import com.txnguard.ingestion.metrics.IngestionMetrics;
import com.txnguard.ingestion.model.DlqErrorEvent;
import com.txnguard.ingestion.model.Transaction;
import com.txnguard.ingestion.producer.DlqPublisher;
import com.txnguard.ingestion.producer.ValidatedTransactionPublisher;
import com.txnguard.ingestion.service.ReservationResult;
import com.txnguard.ingestion.service.ReservationStatus;
import com.txnguard.ingestion.service.TransactionDeduplicationService;
import com.txnguard.ingestion.validation.TransactionSchemaValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Component
@Slf4j
@RequiredArgsConstructor
public class RawTransactionConsumer {

    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    private final ObjectMapper objectMapper;
    private final TransactionSchemaValidator schemaValidator;
    private final DlqPublisher dlqPublisher;
    private final ValidatedTransactionPublisher validatedTransactionPublisher;
    private final TransactionDeduplicationService deduplicationService;
    private final IngestionMetrics ingestionMetrics;

    @KafkaListener(
            topics = "${app.kafka.topic.transactions-raw}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consume(
            String message,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment
    ) {

        String sourceMessageId = topic + ":" + partition + ":" + offset;

        boolean malformedJson = false;
        boolean nullTransaction = false;

        Transaction transaction = null;
        String payloadTxnId = null;

        List<String> schemaErrors = List.of();

        /*
         * First, check JSON syntax without converting it into the
         * Transaction model. This ensures schema validation operates
         * against the original JSON payload.
         *
         * Also extract txnId when the JSON contains a textual value.
         * This allows schema-invalid messages to retain their txnId
         * in the DLQ event.
         */
        try {
            JsonNode rootNode = objectMapper.readTree(message);

            if (rootNode == null) {
                nullTransaction = true;
            } else if (rootNode.isObject()) {
                JsonNode txnIdNode = rootNode.get("txnId");

                if (txnIdNode != null && txnIdNode.isString()) {
                    payloadTxnId = txnIdNode.asString();
                }
            }

        } catch (JacksonException ex) {
            malformedJson = true;
            log.warn("Malformed JSON received at {}", sourceMessageId);
        }

        /*
         * Validate the original JSON against the shared JSON Schema.
         */
        if (!malformedJson && !nullTransaction) {
            try {
                schemaErrors = schemaValidator.validate(message);

            } catch (RuntimeException ex) {
                log.error(
                        "JSON Schema validation failed unexpectedly at {}",
                        sourceMessageId,
                        ex
                );

                ingestionMetrics.incrementRetried();
                acknowledgment.nack(RETRY_DELAY);
                return;
            }
        }

        /*
         * Deserialize only after the schema has accepted the payload.
         */
        if (!malformedJson && !nullTransaction && schemaErrors.isEmpty()) {
            try {
                transaction = objectMapper.readValue(message, Transaction.class);

            } catch (JacksonException ex) {
                log.error(
                        "Could not deserialize schema-valid transaction at {}",
                        sourceMessageId,
                        ex
                );

                ingestionMetrics.incrementRetried();
                acknowledgment.nack(RETRY_DELAY);
                return;
            }
        }

        /*
         * Valid transactions use txnId for idempotency.
         * Invalid payloads use topic-partition-offset.
         */
        String idempotencyId =
                transaction != null && transaction.getTxnId() != null
                        ? transaction.getTxnId().toString()
                        : sourceMessageId;

        ReservationResult reservation;

        try {
            reservation = deduplicationService.reserve(idempotencyId);

        } catch (RuntimeException ex) {
            log.error("Redis reservation failed for {}", idempotencyId, ex);

            ingestionMetrics.incrementRetried();
            acknowledgment.nack(RETRY_DELAY);
            return;
        }

        if (reservation.status() == ReservationStatus.COMPLETED) {
            log.info("Duplicate transaction skipped. ID: {}", idempotencyId);

            ingestionMetrics.incrementDuplicate();
            acknowledgment.acknowledge();
            return;
        }

        if (reservation.status() == ReservationStatus.IN_PROGRESS) {
            log.info("Transaction already in progress. ID: {}", idempotencyId);

            ingestionMetrics.incrementInProgress();
            ingestionMetrics.incrementRetried();
            acknowledgment.nack(RETRY_DELAY);
            return;
        }

        String token = reservation.token();

        try {

            if (malformedJson) {

                publishError(
                        "MALFORMED_JSON",
                        "Failed to parse transaction JSON",
                        null,
                        message,
                        topic,
                        partition,
                        offset
                );

            } else if (nullTransaction) {

                publishError(
                        "NULL_TRANSACTION",
                        "Transaction payload is null",
                        null,
                        message,
                        topic,
                        partition,
                        offset
                );

            } else if (!schemaErrors.isEmpty()) {

                schemaErrors.forEach(error ->
                        log.warn("Transaction schema validation error: {}", error)
                );

                String errorMessage = schemaErrors.stream()
                        .collect(Collectors.joining("; "));

                publishError(
                        "INVALID_TRANSACTION",
                        errorMessage,
                        payloadTxnId,
                        message,
                        topic,
                        partition,
                        offset
                );

            } else if (transaction == null) {

                publishError(
                        "NULL_TRANSACTION",
                        "Transaction could not be deserialized",
                        null,
                        message,
                        topic,
                        partition,
                        offset
                );

            } else {

                validatedTransactionPublisher.publish(transaction);

                ingestionMetrics.incrementValidated();

                log.info(
                        "Valid transaction published. TxnId: {}, SourceAccount: {}",
                        transaction.getTxnId(),
                        transaction.getSourceAccountId()
                );
            }

            /*
             * Mark the message as completed only after successful
             * processing or successful DLQ publishing.
             */
            boolean completed = deduplicationService.markCompleted(
                    idempotencyId,
                    token
            );

            if (!completed) {
                log.warn(
                        "Could not mark transaction completed. ID: {}",
                        idempotencyId
                );

                try {
                    boolean released = deduplicationService.releaseReservation(
                            idempotencyId,
                            token
                    );

                    if (!released) {
                        log.warn(
                                "Could not release reservation for {}",
                                idempotencyId
                        );
                    }
                } catch (RuntimeException releaseException) {
                    log.error(
                            "Failed to release reservation for {}",
                            idempotencyId,
                            releaseException
                    );
                }

                ingestionMetrics.incrementRetried();
                acknowledgment.nack(RETRY_DELAY);
                return;
            }

            acknowledgment.acknowledge();

        } catch (RuntimeException ex) {

            log.error(
                    "Transaction processing failed. ID: {}",
                    idempotencyId,
                    ex
            );

            try {
                boolean released = deduplicationService.releaseReservation(
                        idempotencyId,
                        token
                );

                if (!released) {
                    log.warn("Could not release reservation for {}", idempotencyId);
                }

            } catch (RuntimeException releaseException) {
                log.error(
                        "Failed to release reservation for {}",
                        idempotencyId,
                        releaseException
                );
            }

            ingestionMetrics.incrementRetried();
            acknowledgment.nack(RETRY_DELAY);
        }
    }

    private void publishError(
            String code,
            String errorMessage,
            String txnId,
            String originalPayload,
            String topic,
            int partition,
            long offset
    ) {

        DlqErrorEvent errorEvent = new DlqErrorEvent();

        errorEvent.setCode(code);
        errorEvent.setMessage(errorMessage);
        errorEvent.setTxnId(txnId);
        errorEvent.setTimestamp(Instant.now().toString());
        errorEvent.setOriginalTopic(topic);
        errorEvent.setOriginalPartition(partition);
        errorEvent.setOriginalOffset(offset);
        errorEvent.setOriginalPayload(originalPayload);

        dlqPublisher.publish(errorEvent);

        ingestionMetrics.incrementRejected();

        log.info(
                "Message published to DLQ. Code: {}, Topic: {}, Partition: {}, Offset: {}",
                code,
                topic,
                partition,
                offset
        );
    }
}
