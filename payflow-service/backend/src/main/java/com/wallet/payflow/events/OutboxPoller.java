
package com.wallet.payflow.events;

import com.wallet.payflow.entity.OutboxEvent;
import com.wallet.payflow.enums.OutBoxStatus;
import com.wallet.payflow.repository.OutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class OutboxPoller {

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> payflowKafkaTemplate;
    private final KafkaTemplate<String, String> txnGuardKafkaTemplate;

    public OutboxPoller(
            OutboxEventRepository outboxEventRepository,
            @Qualifier("payflowKafkaTemplate")
            KafkaTemplate<String, String> payflowKafkaTemplate,
            @Qualifier("txnGuardKafkaTemplate")
            KafkaTemplate<String, String> txnGuardKafkaTemplate) {

        this.outboxEventRepository = outboxEventRepository;
        this.payflowKafkaTemplate = payflowKafkaTemplate;
        this.txnGuardKafkaTemplate = txnGuardKafkaTemplate;
    }

    @Scheduled(fixedRate = 5000)
    @Transactional
    public void publishPendingEvents() {

        List<OutboxEvent> pendingEvents =
                outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(
                        OutBoxStatus.PENDING);

        for (OutboxEvent event : pendingEvents) {
            try {
                boolean isTxnGuardEvent =
                        "TXNGUARD_TRANSFER".equals(event.getEventType());

                String topic = isTxnGuardEvent
                        ? "transactions.raw"
                        : "transaction-events";

                KafkaTemplate<String, String> selectedTemplate =
                        isTxnGuardEvent
                                ? txnGuardKafkaTemplate
                                : payflowKafkaTemplate;

                selectedTemplate.send(
                        topic,
                        event.getAggregateId().toString(),
                        event.getPayload()
                ).get(10, TimeUnit.SECONDS);

                event.setStatus(OutBoxStatus.PUBLISHED);
                event.setPublishedAt(LocalDateTime.now());

                log.info("Outbox event {} published to topic {}",
                        event.getId(), topic);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Outbox publishing interrupted", e);
                break;

            } catch (Exception e) {
                event.setRetryCount(event.getRetryCount() + 1);

                if (event.getRetryCount() >= 3) {
                    event.setStatus(OutBoxStatus.FAILED);
                }

                log.error("Failed to publish outbox event {}",
                        event.getId(), e);
            }

            outboxEventRepository.save(event);
        }
    }
}
