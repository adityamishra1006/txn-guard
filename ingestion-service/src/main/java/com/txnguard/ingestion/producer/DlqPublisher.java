package com.txnguard.ingestion.producer;

import com.txnguard.ingestion.model.DlqErrorEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.concurrent.ExecutionException;

@Component
@RequiredArgsConstructor
public class DlqPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topic.transactions-dlq}")
    private String dlqTopic;

    public void publish(DlqErrorEvent errorEvent){

        try{
            String payload = objectMapper.writeValueAsString(errorEvent);

            kafkaTemplate.send(
                    dlqTopic,
                    errorEvent.getTxnId(),
                    payload
            ).get();
        }catch (InterruptedException ex){
            Thread.currentThread().interrupt();
            throw new RuntimeException("DLQ publishing was interupted ", ex);
        }catch (ExecutionException ex){
            throw new RuntimeException("Failed to publish message to DLQ ", ex);
        }
    }
}
