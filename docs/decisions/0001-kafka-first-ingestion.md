# ADR-0001: Kafka-First Transaction Ingestion

- Status: Accepted
- Date: 2027-01-01
- Decision Owners: TxnGuard Engineering Team

## Context

TxnGuard requires a reliable transaction ingestion mechanism that can handle high transaction volumes, validate incoming transaction data, detect duplicate transactions, and distribute transaction events to downstream services.

The ingestion layer must support asynchronous processing, fault tolerance, and clear separation between transaction ingestion and fraud evaluation.

A synchronous REST-based communication model between all services would introduce unnecessary coupling and make it harder to handle traffic spikes and temporary downstream failures.

## Decision

TxnGuard will use Apache Kafka as the primary event backbone for transaction ingestion.

The Ingestion Service consumes raw transaction events from Kafka, validates them against the shared JSON Schema contract, performs Redis-based deduplication, and publishes valid transactions or invalid transaction details to the appropriate Kafka topics.

The architecture uses the following topics:

- `transactions.raw`
- `transactions.validated`
- `transactions.dlq`

The raw transaction contract is maintained at:

`contracts/schemas/transaction-raw.schema.json`

The Ingestion Service uses the shared contract for validating incoming transaction messages.

## Transaction Validation

Incoming transaction messages must conform to the shared JSON Schema contract.

Invalid messages must not proceed to the validated transaction topic.

Instead, invalid messages are published to the dead-letter queue with relevant error information, including the original payload and Kafka source metadata.

The transaction model also contains Jakarta Bean Validation annotations. Runtime payload validation is performed through the JSON Schema validator.

Unknown country codes must not be treated as real countries or automatically trusted.

## Delivery and Deduplication

Kafka delivery is treated as at-least-once.

The Ingestion Service must use `txnId` to ensure duplicate transactions do not produce duplicate validated events under normal successful processing.

Consumer offset management must ensure that messages are not acknowledged before their processing outcome has been safely published.

### Redis Reservation Lifecycle

The Ingestion Service uses Redis to coordinate transaction processing and prevent concurrent duplicate processing.

The Redis key prefix is:

`txnguard:ingestion:txn:`

The deduplication lifecycle uses two stored states:

| Stored State | Meaning |
|---|---|
| RESERVED | Transaction is currently being processed |
| COMPLETED | Transaction processing has completed successfully |

The reservation operation can also return `IN_PROGRESS` when another processing attempt currently owns the reservation. This is an operation outcome, not a separate stored Redis state.

TTL configuration:

| State | TTL |
|---|---:|
| Reservation | 5 minutes |
| Completed transaction | 24 hours |

The service uses token-based reservation ownership.

A reservation can only be completed or released when the supplied token matches the token currently stored in Redis.

For schema-valid transactions, `txnId` is used as the idempotency key.

For invalid or unprocessable records that cannot be deserialized into a transaction, the source Kafka topic, partition and offset are used as the fallback idempotency key.

This protects against repeated processing of the same Kafka record. A new Kafka record with the same invalid payload has a different offset and is treated as a separate record.

### Acknowledgement and Retry Behaviour

The consumer uses manual Kafka acknowledgements with automatic offset commits disabled.

The processing order is:

1. Parse the incoming Kafka message and extract the transaction ID when possible.
2. Validate the original payload against the JSON Schema.
3. Deserialize schema-valid payloads into the transaction model.
4. Determine the idempotency key:
    - Use `txnId` for successfully deserialized transactions.
    - Use the source Kafka topic, partition and offset for invalid or unprocessable records.
5. Reserve the idempotency key in Redis.
6. Publish the transaction to the validated topic or the error event to the DLQ.
7. Mark the Redis reservation as completed.
8. Acknowledge the consumed Kafka record.

If processing fails, the consumer attempts to release its reservation and requests retry through negative acknowledgement.

The current retry delay is five seconds.

If Redis completion fails after a Kafka publication succeeds, the consumer may retry and publish the event again. This is an inherent coordination limitation between Kafka publication and Redis state updates.

Therefore, the system provides at-least-once delivery and does not claim end-to-end exactly-once processing.

## Producer Reliability

The Ingestion Service configures Kafka producers with:

- `acks=all`
- `retries=10`
- `enable.idempotence=true`
- `delivery.timeout.ms=120000`
- `request.timeout.ms=30000`
- `max.in.flight.requests.per.connection=5`

Producer idempotence protects against duplicate writes caused by producer retries within a producer session.

It does not eliminate duplicates caused by consumer redelivery or failures between Kafka publication and Redis completion.

The local development environment uses a single Kafka broker. Consequently, `acks=all` does not provide multi-broker durability or high availability.

## Consequences

### Benefits

- Asynchronous transaction ingestion.
- Separation between ingestion and downstream processing.
- Shared transaction contract across services.
- Invalid events are isolated for investigation.
- Duplicate transactions can be handled idempotently.
- Kafka provides durable asynchronous communication.
- Redis reservation tokens protect against concurrent processing.
- Manual acknowledgements allow processing outcomes to control offset progression.

### Trade-offs

- Additional Kafka topics and consumer configuration are required.
- Ingestion must handle retries and duplicate delivery.
- Redis availability is required for deduplication.
- Publishing a validated event and committing a consumed offset require careful coordination to avoid message loss or duplication.
- Producer idempotence alone does not guarantee exactly-once processing across Kafka and Redis.
- A single-broker development environment does not provide broker-level high availability.

## Implementation Scope

This decision establishes the event contract and architecture.

The M3 Ingestion Service implementation includes:

- Kafka raw transaction consumption.
- JSON Schema validation.
- Redis-based transaction deduplication.
- Five-minute reservation TTL.
- Twenty-four-hour completion TTL.
- Manual Kafka acknowledgement.
- Retry and reservation release handling.
- Validated transaction publishing.
- Invalid message publishing to the DLQ.
- Kafka producer reliability configuration.
- Unit and Redis integration tests.
- End-to-end verification of valid, duplicate and invalid transaction paths.
- Redis and Kafka connectivity recovery verification.
- Prometheus metrics and scraping verification.

Further service-level implementation, integration and observability work will be completed in subsequent milestones.
