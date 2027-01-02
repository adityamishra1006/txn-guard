# TxnGuard – Real-Time Fraud Detection Platform

TxnGuard is an event-driven, microservices-based fraud detection platform designed to analyze financial transactions, identify suspicious behavior, calculate fraud risk scores, and generate fraud alerts.

The platform uses Apache Kafka for asynchronous event communication, Redis for transaction deduplication, PostgreSQL for persistent storage, and a machine learning service for fraud probability scoring.

---

## Project Overview

TxnGuard aims to provide a scalable backend architecture for real-time financial transaction monitoring and fraud detection.

The platform follows a Kafka-first architecture in which transaction events are published to Kafka and processed asynchronously by independent services.

### Key Capabilities

- Kafka-based transaction ingestion.
- JSON Schema-based transaction validation.
- Redis-based transaction deduplication.
- Dead Letter Queue (DLQ) handling for invalid messages.
- Rule-based fraud detection.
- Machine learning-based fraud probability scoring.
- Risk-based transaction decisions.
- Fraud alert generation.
- Monitoring through Prometheus and Grafana.
- Distributed tracing using OpenTelemetry and Jaeger.

---

## Architecture

The platform follows an event-driven microservices architecture.

### Technology Stack

| Component | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2 |
| API Gateway | Spring Cloud Gateway |
| Authentication | Spring Security, JWT RS256 |
| Messaging | Apache Kafka 4.1.1 |
| Stream Processing | Kafka Streams |
| Cache | Redis 7 |
| Database | PostgreSQL 18 |
| ML Service | Python 3.11, FastAPI, XGBoost |
| Frontend | Angular |
| Monitoring | Prometheus, Grafana |
| Distributed Tracing | OpenTelemetry, Jaeger |
| Containerization | Docker, Docker Compose |
| Build Tool | Maven |

### Application Services

| Service | Port | Responsibility |
|---|---:|---|
| API Gateway | 8080 | Routing, authentication enforcement and rate limiting |
| Auth Service | 8081 | Authentication, JWT issuance and user management |
| Ingestion Service | 8082 | Transaction consumption, validation, deduplication and Kafka publishing |
| Rules Engine | 8083 | Real-time fraud rule evaluation |
| Decision Service | 8084 | Combines rule scores and ML probability |
| Alert Service | 8085 | Fraud alert creation and resolution |
| Query Service | 8086 | Read APIs and dashboard data |
| ML Scoring Service | 8090 | Machine learning-based fraud probability |
| Angular Dashboard | 4200 | Analyst dashboard |

---

## Transaction Processing Flow

The transaction processing pipeline follows these steps:

1. Transaction producers, such as PayFlow, publish incoming transactions to the `transactions.raw` Kafka topic.
2. Ingestion Service consumes events from `transactions.raw`.
3. Incoming JSON messages are validated against the shared JSON Schema contract.
4. Redis-based deduplication prevents repeated processing of completed transactions.
5. Valid transactions are published to `transactions.validated`.
6. Invalid or unprocessable messages are published to `transactions.dlq`.
7. Rules Engine consumes validated transactions and evaluates fraud rules.
8. Rules Engine publishes evaluation results to `transactions.rules-evaluated`.
9. Decision Service combines rule scores and ML probability to calculate the final fraud score.
10. Alert Service creates alerts for REVIEW and BLOCK decisions.
11. Query Service updates read models.
12. Analysts access transaction and alert information through the dashboard.

### Transaction Flow

```text
                 Transaction Producer
                         |
                         v
                  transactions.raw
                         |
                         v
                 Ingestion Service
                         |
                         v
                JSON Schema Validation
                         |
                         v
                  Redis Deduplication
                         |
                   +-----+-----+
                   |           |
                 Valid       Invalid
                   |           |
                   v           v
       transactions.validated  transactions.dlq
                   |
                   v
                Rules Engine
                   |
                   v
        transactions.rules-evaluated
                   |
                   v
             Decision Service
                   |
              +----+----+
              |         |
            ML Score  Rule Score
              |         |
              +----+----+
                   |
                   v
              Final Decision
                   |
                   v
               Alert Service
                   |
                   v
               Query Service
                   |
                   v
             Analyst Dashboard
```

---

## Kafka Topics

| Topic | Purpose |
|---|---|
| `transactions.raw` | Incoming transactions from producers |
| `transactions.validated` | Validated transactions that pass ingestion deduplication |
| `transactions.rules-evaluated` | Fraud rule evaluation results |
| `transactions.decisions` | Final fraud decisions |
| `alerts.events` | Alert lifecycle events |
| `transactions.dlq` | Invalid or unprocessable messages |

### Local Kafka Configuration

- Partitions: 3 for configured ingestion topics.
- Replication factor: 1.
- Broker mode: KRaft.
- Kafka version: 4.1.1.

The local environment uses a single Kafka broker. Therefore, replication factor 1 does not provide multi-broker fault tolerance.

---

## M3 – Ingestion Service

The Ingestion Service is the Kafka-first entry point for transaction events.

It consumes raw transaction messages, validates their structure against the shared JSON Schema contract, prevents duplicate processing using Redis, and routes messages to the appropriate Kafka topic.

### 1. Transaction Validation

Incoming transactions are validated against the shared JSON Schema contract:

`contracts/schemas/transaction-raw.schema.json`

The validation process checks:

- Required transaction fields.
- Transaction ID format.
- Timestamp format.
- Transaction type and channel values.
- Positive transaction amount.
- Three-character uppercase currency codes.
- Two-character country codes.
- Non-negative account balance values.
- Schema version.

Invalid JSON, schema-invalid messages and unprocessable transactions are routed to the Dead Letter Queue.

DLQ events preserve:

- Original message payload.
- Original Kafka topic.
- Original partition.
- Original offset.
- Error code and message.

The transaction model also contains Jakarta Bean Validation annotations. Runtime ingestion validation currently relies on the shared JSON Schema validator.

### 2. Redis-Based Deduplication

Redis provides atomic transaction reservation and completion tracking.

Key prefix:

```text
txnguard:ingestion:txn:
```

#### Processing States

| State | Meaning |
|---|---|
| RESERVED | Transaction processing has been reserved |
| IN_PROGRESS | Another processing attempt currently owns the reservation |
| COMPLETED | Transaction processing has completed successfully |

#### TTL Configuration

| State | TTL |
|---|---:|
| Processing reservation | 5 minutes |
| Completed transaction | 24 hours |

The reservation mechanism uses unique tokens to protect ownership.

Redis atomic scripts ensure that:

- A transaction is reserved only when it is not already present.
- Completed transactions are identified and skipped.
- Transactions currently being processed are detected.
- Completion is allowed only when the reservation token matches.
- Reservation release is allowed only when the token matches.

For successfully deserialized transactions, `txnId` is used as the idempotency key.

For messages that cannot be deserialized into a transaction, the source Kafka topic, partition and offset are used as the fallback idempotency key.

A new Kafka record containing the same invalid payload has a different offset and is treated as a separate record.

### 3. Kafka Acknowledgement and Retry Handling

The Ingestion Service uses manual Kafka acknowledgement with automatic offset commits disabled.

Processing sequence:

1. Parse the incoming JSON message.
2. Validate the message against the JSON Schema contract.
3. Deserialize schema-valid messages into the transaction model.
4. Derive the idempotency key and reserve the transaction in Redis.
5. Publish valid transactions to `transactions.validated` or invalid messages to `transactions.dlq`.
6. Mark the Redis reservation as completed.
7. Acknowledge the consumed Kafka record.

Already completed transactions are acknowledged and skipped.

Retryable processing failures trigger a negative acknowledgement with a five-second delay.

Failed processing attempts try to release their Redis reservation. If the reservation cannot be released, its five-minute TTL allows it to expire.

If Kafka publication succeeds but Redis completion fails, a retry may publish the event again. The current implementation therefore does not provide an end-to-end exactly-once guarantee.

### 4. Kafka Producer Reliability

The ingestion service uses the following producer settings:

| Property | Value |
|---|---|
| Acknowledgements | `all` |
| Retries | `10` |
| Idempotence | Enabled |
| Delivery Timeout | `120000 ms` |
| Request Timeout | `30000 ms` |
| Maximum In-Flight Requests | `5` |

Producer idempotence helps prevent duplicate writes caused by producer retries within a producer session.

However, it does not eliminate duplicates caused by consumer redelivery or failures between Kafka publication and Redis completion.

The ingestion pipeline provides **at-least-once processing semantics**, not an end-to-end exactly-once guarantee.

### 5. Health and Monitoring

The ingestion service exposes:

| Endpoint | Purpose |
|---|---|
| `/actuator/health` | Application and dependency health |
| `/actuator/metrics` | Application metrics |
| `/actuator/prometheus` | Prometheus metrics export |
| `/actuator/info` | Application information |

The ingestion message counter is:

```text
txnguard.ingestion.messages
```

It uses the following outcome tags:

| Outcome | Meaning |
|---|---|
| `validated` | Valid transaction publication recorded |
| `rejected` | Invalid transaction DLQ publication recorded |
| `duplicate` | Previously completed transaction skipped |
| `retried` | Processing attempt requested for retry |
| `in_progress` | Transaction reservation already exists |

These are cumulative event counters, not current-state gauges.

Prometheus scrapes the ingestion service through:

```text
http://host.docker.internal:8082/actuator/prometheus
```

---

## Redis Configuration

Redis is used for short-lived application state and transaction deduplication.

The Ingestion Service uses environment-based configuration:

| Environment Variable | Default |
|---|---|
| `REDIS_HOST` | `localhost` |
| `REDIS_PORT` | `6380` |

Redis availability is required for the ingestion deduplication mechanism.

---

## Fraud Detection Rules

The Rules Engine evaluates incoming validated transactions using configurable fraud detection rules.

Planned rules include:

- `HIGH_VALUE`
- `HIGH_RISK_COUNTRY`
- `VELOCITY_COUNT`
- `VELOCITY_AMOUNT`
- `COUNTRY_CHANGE`
- `AMOUNT_SPIKE`
- `NEW_BENEFICIARY_HIGH_VALUE`
- `STRUCTURING`

Unknown country codes such as `ZZ` represent unknown or unavailable country information. They must not automatically be classified as high-risk countries.

---

## Decision Strategy

The Decision Service combines rule-based scoring and machine learning probability.

### Final Fraud Score

```text
finalScore = (0.5 × ruleScore) + (0.5 × ML Probability × 100)
```

### Decision Thresholds

| Score | Decision |
|---|---|
| Below 40 | APPROVE |
| 40–74 | REVIEW |
| 75 and above | BLOCK |

A configurable hard override can block transactions matching `HIGH_RISK_COUNTRY` and `HIGH_VALUE` together.

If ML scoring is unavailable or exceeds the configured latency threshold, the system falls back to rules-only scoring.

---

## Monitoring and Observability

TxnGuard uses monitoring and observability tools to track application health, metrics and distributed request execution.

| Tool | Responsibility |
|---|---|
| Prometheus | Metrics collection |
| Grafana | Metrics visualization |
| OpenTelemetry | Distributed tracing instrumentation |
| Jaeger | Trace storage and visualization |
| Spring Boot Actuator | Application health and metrics endpoints |

The ingestion service has been verified as a Prometheus scrape target. Other service targets depend on their respective services being running.

---

## Database Ownership

Each service owns its respective database to maintain service independence.

| Database | Owner | Purpose |
|---|---|---|
| `fraude_auth_db` | Auth Service | Authentication and users |
| `decision_db` | Decision Service | Fraud decisions and outbox |
| `alert_db` | Alert Service | Alerts, notes and outbox |
| `query_db` | Query Service | Read models and dashboard queries |

Redis is used for short-lived state and caching, with service-specific key prefixes.

---

## Testing

The project uses JUnit, Mockito and integration testing to verify application behavior.

### Run Ingestion Service Tests

From the repository root:

```powershell
cd ingestion-service
.\mvnw.cmd test
```

### Run Redis Integration Tests

Redis integration tests are opt-in and require the TxnGuard Redis instance to be available.

```powershell
cd ingestion-service
.\mvnw.cmd "-Dredis.integration=true" "-Dtest=TransactionDeduplicationServiceIntegrationTest" test
```

### Verified M3 Test Results

The normal ingestion module test run completed with:

```text
Tests run: 36
Failures: 0
Errors: 0
Skipped: 12
BUILD SUCCESS
```

The 12 Redis integration tests were executed separately with the integration property enabled:

```text
Tests run: 12
Failures: 0
Errors: 0
Skipped: 0
BUILD SUCCESS
```

Across both runs, **36 unique tests passed with no failures or errors**.

### End-to-End Verification

The following M3 scenarios were verified:

- Valid transaction published to `transactions.validated`.
- Duplicate valid transaction skipped.
- Invalid transaction published to `transactions.dlq`.
- Original invalid payload and Kafka metadata preserved.
- Redis completion state and 24-hour TTL verified.
- Redis connectivity failure and recovery verified.
- Kafka connectivity failure and recovery verified.
- Consumer group caught up with zero lag after recovery.
- Ingestion health and dependency checks verified.
- Prometheus ingestion metrics exposed and scraped successfully.

The Kafka connectivity recovery test verified eventual processing after restoring connectivity. It did not independently isolate producer-only retry behavior.

---

## Project Structure

```text
txn-guard/
│
├── contracts/
│   ├── schemas/
│   │   ├── transaction-raw.schema.json
│   │   └── error.schema.json
│   └── validate_contracts.py
│
├── docs/
│   ├── decisions/
│   ├── service-catalog.md
│   └── service-checklist.md
│
├── infra/
│   ├── kafka/
│   ├── postgres/
│   └── prometheus/
│
├── ingestion-service/
│   ├── src/
│   │   ├── main/
│   │   │   └── resources/
│   │   │       ├── schema/
│   │   │       └── application.yaml
│   │   └── test/
│   └── pom.xml
│
├── docker-compose.yml
├── .env.example
└── README.md
```

---

## Development Principles

TxnGuard follows these architectural principles:

- Independent microservices.
- Event-driven communication.
- Kafka-first transaction ingestion.
- At-least-once message delivery.
- Redis-based transaction deduplication using `txnId` for valid transactions.
- Database ownership per service.
- Environment-based configuration.
- No secrets committed to Git.
- JSON Schema-based event contracts.
- Original Kafka metadata and payload retained for failed messages.
- Unknown country codes must not trigger country-based fraud rules.
- Automated testing and CI pipelines.

---

## Development Status

TxnGuard is being developed incrementally.

### Completed – M3 Ingestion

- Repository and infrastructure setup.
- Kafka transaction event contracts.
- Kafka raw transaction consumer.
- Transaction model and JSON Schema validation.
- Invalid transaction detection and DLQ publishing.
- Redis-based atomic deduplication.
- Five-minute reservation TTL.
- Twenty-four-hour completion TTL.
- Manual Kafka acknowledgement and retry handling.
- Kafka producer reliability configuration.
- Kafka and Redis health checks.
- Ingestion outcome metrics and Prometheus exposition.
- Consumer and publisher unit tests.
- Redis deduplication integration tests.
- Valid, duplicate and invalid transaction end-to-end verification.
- Redis and Kafka connectivity recovery verification.
- Prometheus scraping verification.

### Remaining Work

- Isolated producer-only retry behavior test.
- Additional manual acknowledgement runtime verification.
- Structured JSON logging.
- Distributed trace propagation.
- OpenTelemetry instrumentation.
- Graceful shutdown verification.
- Dockerfile review.
- GitHub Actions CI workflow review.
- Subsequent microservice implementation and integration.

---

## Getting Started

1. Clone the repository:

```bash
git clone https://github.com/adityamishra1006/txn-guard.git
cd txn-guard
```

2. Create your local environment configuration from `.env.example`.

3. Configure the required environment variables.

4. Start the required infrastructure using the repository's documented local development setup.

5. Build and run individual services as their implementation becomes available.

**Important:** Never commit `.env` files, passwords, JWT secrets, private keys or other credentials to Git.
```
