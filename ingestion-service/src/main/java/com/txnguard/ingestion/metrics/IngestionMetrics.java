package com.txnguard.ingestion.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class IngestionMetrics {
    private final Counter validated;
    private final Counter rejected;
    private final Counter duplicate;
    private final Counter retried;
    private final Counter inProgress;

    public IngestionMetrics(MeterRegistry registry) {
        this.validated = createCounter(registry, "validated");
        this.rejected = createCounter(registry, "rejected");
        this.duplicate = createCounter(registry, "duplicate");
        this.retried = createCounter(registry, "retried");
        this.inProgress = createCounter(registry, "in_progress");
    }

    private Counter createCounter(MeterRegistry registry, String outcome){
        return Counter.builder("txnguard.ingestion.messages")
                .description("Number of ingestion messages by processing outcome")
                .tag("outcome", outcome)
                .register(registry);
    }

    public void incrementValidated() {
        validated.increment();
    }

    public void incrementRejected() {
        rejected.increment();
    }

    public void incrementDuplicate() {
        duplicate.increment();
    }

    public void incrementRetried() {
        retried.increment();
    }

    public void incrementInProgress() {
        inProgress.increment();
    }
}
