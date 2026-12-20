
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
| Caching | Redis 7 |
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
| Redis | 6379 |
| Prometheus | 9091 |
| Jaeger UI | 16686 |
| Jaeger OTLP gRPC | 4317 |
| Jaeger OTLP HTTP | 4318 |

Infrastructure configuration is maintained in `docker-compose.yml`.

Environment-specific configuration should be supplied through a local `.env` file. Use `.env.example` as the reference.

Never commit `.env` files or credentials.

## Development Status

The platform is being developed incrementally.

- Microservices are maintained independently.
- JSON Schemas in `contracts/` define shared event agreements.
- Kafka is the primary event transport.
- Individual services own their own implementation and data.
- Additional infrastructure and technologies will be introduced as required by each development phase.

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
