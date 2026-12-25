package com.txnguard.ingestion.producer;

import com.txnguard.ingestion.model.Transaction;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.concurrent.ExecutionException;

@Component
@RequiredArgsConstructor
public class ValidatedTransactionPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.kafka.topic.transactions-validated}")
    private String validatedTopic;

    public void publish(Transaction transaction){
        try{
            String payload = objectMapper.writeValueAsString(transaction);

            kafkaTemplate.send(
                    validatedTopic,
                    transaction.getSourceAccountId(),
                    payload
            ).get();
        }catch (InterruptedException ex){
            Thread.currentThread().interrupt();
            throw new RuntimeException(
                    "Validated transaction publishing was interrupted", ex
            );
        }catch (ExecutionException ex){
            throw new RuntimeException(
                    "Failed to publish validated transaction", ex);
        }
    }

}
