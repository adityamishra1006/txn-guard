
# ADR-0001: Kafka-First Transaction Ingestion

- Status: Accepted
- Date: 2026-12-21
- Decision owners: TxnGuard engineering

## Context

TxnGuard receives financial transactions from multiple producers, including PayFlow.

The platform needs a consistent ingestion mechanism that validates incoming events, prevents duplicate processing, and isolates invalid messages without blocking downstream fraud analysis.

Directly coupling transaction producers to the Ingestion Service would increase service dependencies and make future integrations more difficult.

## Decision

TxnGuard will use a Kafka-first ingestion architecture.

All transaction producers publish incoming events to `transactions.raw`.

The Ingestion Service consumes events from this topic and performs:

1. JSON Schema validation.
2. Transaction deduplication using `txnId`.
3. Publication of valid transactions to `transactions.validated`.
4. Publication of invalid or unprocessable messages to `transactions.dlq`.

Validated transactions are published using `sourceAccountId` as the Kafka message key to preserve per-source-account partition ordering.

The original Kafka topic, partition, offset, and original payload will be retained in DLQ error events for investigation.

## Kafka Topic Responsibilities

| Topic | Responsibility |
|---|---|
| transactions.raw | Incoming producer events |
| transactions.validated | Validated and deduplicated transactions |
| transactions.rules-evaluated | Fraud rule evaluation results |
| transactions.decisions | Final fraud decisions |
| alerts.events | Alert lifecycle events |
| transactions.dlq | Invalid or unprocessable messages |

## Country Code Handling

Country fields must accept two-character country codes.

`ZZ` represents unknown or unavailable country information.

Unknown country codes must not be treated as real countries or automatically trigger HIGH_RISK_COUNTRY fraud rules.

## Delivery and Idempotency

Kafka delivery is treated as at-least-once.

The Ingestion Service must use `txnId` to ensure duplicate transactions do not produce duplicate validated events.

Consumer offset management must ensure that messages are not acknowledged before their processing outcome has been safely published.

## Consequences

### Benefits

- Producers are decoupled from ingestion processing.
- Multiple transaction producers can use the same event contract.
- Invalid events are isolated for investigation.
- Duplicate transactions can be handled idempotently.
- Kafka provides durable asynchronous communication.

### Trade-offs

- Additional Kafka topics and consumer configuration are required.
- Ingestion must handle retries and duplicate delivery.
- Publishing a validated event and committing a consumed offset require careful coordination to avoid message loss or duplication.

## Implementation Scope

This decision establishes the event contract and architecture.

The Ingestion Service implementation, retry handling, deduplication storage, and end-to-end verification will be completed in subsequent milestones.
