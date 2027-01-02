
# TxnGuard

TxnGuard is an independent, event-driven fraud detection platform designed to analyze financial transactions, identify suspicious activities, calculate fraud risk scores, and generate fraud alerts.

The platform combines rule-based fraud detection with machine-learning-based risk scoring using independently deployable microservices.

## Architecture

TxnGuard follows a microservices architecture with Apache Kafka for asynchronous event communication.

### Application Services

| Service | Port | Responsibility |
|---|---:|---|
| API Gateway | 8080 | Request routing and security |
| Auth Service | 8081 | Authentication and JWT management |
| Ingestion Service | 8082 | Transaction validation and ingestion |
| Rules Engine Service | 8083 | Rule-based fraud detection |
| Decision Service | 8084 | Final fraud decision |
| Alert Service | 8085 | Fraud alert lifecycle |
| Query Service | 8086 | Read APIs and query operations |
| ML Scoring Service | 8090 | Machine-learning fraud probability |
| Angular Dashboard | 4200 | Analyst interface |

### Event Sources

PayFlow is a separate digital wallet application. It publishes transaction events to TxnGuard through Kafka. TxnGuard does not depend on a dedicated PayFlow connector.

A transaction simulator is planned as another potential event source.

## Technology Stack

| Category | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2.0 |
| API Gateway | Spring Cloud Gateway |
| Security | Spring Security, JWT |
| Messaging | Apache Kafka 4.1.1 |
| Messaging Extensions | Kafka Streams (planned) |
| Caching and Deduplication | Redis 7 |
| Database | PostgreSQL 18 |
| Machine Learning | Python 3.11, FastAPI, XGBoost |
| Frontend | Angular |
| Monitoring | Prometheus, Grafana |
| Distributed Tracing | OpenTelemetry, Jaeger |
| Containerization | Docker |

## Project Structure

```text
txn-guard/
|-- .github/
|-- api-gateway/
|-- auth-service/
|-- ingestion-service/
|-- rules-engine-service/
|-- decision-service/
|-- alert-service/
|-- query-service/
|-- ml-scoring-service/
|-- dashboard/
|-- payflow-service/
|-- contracts/
|   |-- schemas/
|   |-- examples/
|   `-- validate_contracts.py
|-- infra/
|   |-- kafka/
|   |-- postgres/
|   |-- prometheus/
|   `-- grafana/
|-- docs/
|-- transaction-simulator/ (planned)
|-- docker-compose.yml
|-- .env.example
|-- .gitignore
|-- Makefile
`-- README.md
```

## Infrastructure

The local infrastructure includes:

| Component | Default Host Port |
|---|---:|
| Kafka | 9092 |
| Kafka UI | 8089 |
| TxnGuard Redis | 6380 |
| Prometheus | 9091 |
| Jaeger UI | 16686 |
| Jaeger OTLP gRPC | 4317 |
| Jaeger OTLP HTTP | 4318 |

Infrastructure configuration is maintained in `docker-compose.yml`.

Environment-specific configuration should be supplied through a local `.env` file. Use `.env.example` as the reference.

Never commit `.env` files or credentials.

## Ingestion Service

The Ingestion Service is the Kafka-first entry point for transaction events.

It consumes raw transaction events, validates their structure against the shared JSON Schema contract, prevents duplicate processing using Redis, and routes messages to the appropriate Kafka topic.

### Transaction Processing Flow

```text
             transactions.raw
                    |
                    v
          Raw Transaction Consumer
                    |
                    v
              JSON Parsing
                    |
                    v
          JSON Schema Validation
                    |
                    v
          Transaction Deserialization
          (schema-valid messages)
                    |
                    v
           Redis Deduplication
                    |
               +----+----+
               |         |
             Valid     Invalid
               |         |
               v         v
       transactions.  transactions.
         validated        dlq
```

### Kafka Topics

| Topic | Purpose |
|---|---|
| `transactions.raw` | Incoming raw transaction events |
| `transactions.validated` | Successfully validated transactions |
| `transactions.dlq` | Invalid or malformed transaction events |

Validated transactions are published using `sourceAccountId` as the Kafka message key to preserve partition-level ordering for the same source account.

DLQ events retain the original topic, partition, offset, and payload for investigation.

### Validation

The ingestion pipeline validates incoming messages against the shared JSON Schema contract.

The validation process checks the transaction structure and field constraints before deserialization into the transaction model.

Invalid or malformed messages are routed to the Dead Letter Queue (DLQ), preserving the original payload and Kafka metadata.

### Redis Deduplication

Redis provides atomic transaction reservation and completion tracking.

The ingestion service uses the following key prefix:

```text
txnguard:ingestion:txn:
```

The deduplication process follows these rules:

- A transaction is reserved in Redis before publishing its processing outcome to Kafka.
- Transactions already marked as completed are skipped.
- Transactions currently being processed are retried after a delay.
- Failed processing releases the reservation when the current reservation token still belongs to the failed attempt.
- Completed transaction identifiers are retained for 24 hours.
- Active reservations have a 5-minute TTL.

Redis operations use atomic scripts to protect reservation, completion and release operations against stale reservation tokens.

### Retry and Delivery Semantics

The ingestion service uses manual Kafka acknowledgement.

- Successfully processed messages are acknowledged after publishing and Redis completion.
- Already completed transactions are acknowledged and skipped.
- Retryable processing failures are negatively acknowledged with a 5-second delay.
- Failed processing attempts attempt to release their Redis reservation.
- Reservation expiry provides recovery if a reservation cannot be released.

The ingestion pipeline provides **at-least-once processing semantics**, not exactly-once delivery.

Kafka producer idempotence reduces duplicate writes caused by producer retries within a producer session. It does not eliminate every possible duplicate across consumer redelivery or application recovery. Downstream consumers should also implement idempotent processing.

### Kafka Producer Reliability

The ingestion service configures its Kafka producers with:

- `acks=all`
- `retries=10`
- `enable.idempotence=true`
- `delivery.timeout.ms=120000`
- `request.timeout.ms=30000`
- `max.in.flight.requests.per.connection=5`

These settings improve producer reliability and enable Kafka producer idempotence.

The local TxnGuard Kafka environment uses a single broker, so `acks=all` does not provide multi-broker replication durability.

### Configuration

The ingestion service uses environment-based configuration.

| Variable | Default | Purpose |
|---|---|---|
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka broker address |
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6380` | Redis host port |

The application listens on port `8082`.

### Running the Ingestion Service

From the repository root, run:

```powershell
.\ingestion-service\mvnw.cmd -f .\ingestion-service\pom.xml spring-boot:run
```

Ensure the TxnGuard Kafka broker and Redis instance are available before starting the application.

### Health Checks

Spring Boot Actuator exposes application and dependency health information.

| Endpoint | Purpose |
|---|---|
| `/actuator/health` | Overall application health |
| `/actuator/health/kafka` | Kafka broker connectivity |
| `/actuator/health/redis` | Redis connectivity |
| `/actuator/health/liveness` | Application liveness |
| `/actuator/health/readiness` | Application readiness |

### Metrics and Monitoring

The ingestion service exposes Micrometer metrics through Actuator.

| Endpoint | Purpose |
|---|---|
| `/actuator/metrics` | Available application metrics |
| `/actuator/metrics/txnguard.ingestion.messages` | Ingestion outcome counters |
| `/actuator/prometheus` | Prometheus-compatible metrics |

The custom metric `txnguard.ingestion.messages` tracks these outcomes:

| Outcome | Meaning |
|---|---|
| `validated` | Successfully validated and published transactions |
| `rejected` | Messages successfully routed to the DLQ |
| `duplicate` | Already completed transactions skipped |
| `retried` | Processing attempts scheduled for retry |
| `in_progress` | Transactions already being processed |

Prometheus exposes the counter as:

```text
txnguard_ingestion_messages_total
```

Prometheus is configured to scrape the Ingestion Service through:

```text
http://host.docker.internal:8082/actuator/prometheus
```

## Development Status

The platform is being developed incrementally.

- Microservices are maintained independently.
- JSON Schemas in `contracts/` define shared event agreements.
- Kafka is the primary event transport.
- Individual services own their own implementation and data.
- Additional infrastructure and technologies will be introduced as required by each development phase.

### Completed Development Work

- Repository and infrastructure setup.
- Kafka transaction event contracts.
- Initial Kafka-first ingestion implementation.
- Transaction JSON deserialization and JSON Schema validation.
- Invalid transaction detection and DLQ publishing.
- Redis-based atomic deduplication.
- Five-minute reservation TTL and 24-hour completion TTL.
- Manual Kafka acknowledgement and retry handling.
- Kafka producer reliability configuration.
- Kafka and Redis health checks.
- Ingestion outcome metrics and Prometheus exposition.
- Consumer and publisher unit tests.
- Redis deduplication integration tests.
- Valid transaction end-to-end verification.
- Duplicate transaction handling verification.
- Invalid transaction routing to the DLQ.
- Redis and Kafka connectivity recovery verification.
- Prometheus scraping verification for the Ingestion Service.

## Testing

From the repository root:

Run the ingestion service unit tests:

```powershell
.\ingestion-service\mvnw.cmd -f .\ingestion-service\pom.xml test
```

Run the Redis integration tests:

```powershell
.\ingestion-service\mvnw.cmd -f .\ingestion-service\pom.xml "-Dredis.integration=true" test
```

Redis integration tests are opt-in and require the TxnGuard Redis instance to be available.

### Verified Test Results

The ingestion module's normal test run completed with:

```text
Tests run: 36
Failures: 0
Errors: 0
Skipped: 12
BUILD SUCCESS
```

The 12 Redis integration tests were then executed separately with the integration property enabled:

```text
Tests run: 12
Failures: 0
Errors: 0
Skipped: 0
BUILD SUCCESS
```

Across both runs, 36 unique tests passed with no failures or errors.

## Getting Started

1. Clone the repository.
2. Create a local `.env` file from `.env.example`.
3. Configure the required local environment variables.
4. Validate infrastructure configuration:

```powershell
docker compose config
```

5. Start or run individual services according to their development documentation.

**Note:** Do not run Docker Compose lifecycle commands against an already-running shared infrastructure environment without first confirming the intended containers and ports.
