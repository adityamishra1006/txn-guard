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
| Ingestion Service | 8082 | Transaction ingestion |
| Rules Engine Service | 8083 | Rule-based fraud detection |
| Decision Service | 8084 | Final fraud decision |
| Alert Service | 8085 | Fraud alert lifecycle |
| Query Service | 8086 | Read APIs and query operations |
| ML Scoring Service | 8090 | Machine-learning fraud probability |
| Angular Dashboard | 4200 | Analyst interface |

## Technology Stack

| Category | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2 |
| API Gateway | Spring Cloud Gateway |
| Security | Spring Security, JWT (RS256) |
| Messaging | Apache Kafka 4.1.1, Kafka Streams |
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
├── .github/
├── api-gateway/
├── auth-service/
├── ingestion-service/
├── rules-engine-service/
├── decision-service/
├── alert-service/
├── query-service/
├── ml-scoring-service/
├── dashboard/
├── contracts/
│   ├── schemas/
│   ├── examples/
│   ├── requirements-validation.txt
│   └── validate_contracts.py
├── infra/
│   ├── kafka/
│   ├── postgres/
│   ├── prometheus/
│   └── grafana/
├── docs/
│   ├── service-catalog.md
│   └── service-checklist.md
├── transaction-simulator/
├── docker-compose.yml
├── .env.example
├── .gitignore
├── Makefile
└── README.mdtxn-guard/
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
|-- contracts/
|   |-- schemas/
|   |-- examples/
|   |-- requirements-validation.txt
|   `-- validate_contracts.py
|-- infra/
|   |-- kafka/
|   |-- postgres/
|   |-- prometheus/
|   `-- grafana/
|-- docs/
|   |-- service-catalog.md
|   `-- service-checklist.md
|-- transaction-simulator/
|-- docker-compose.yml
|-- .env.example
|-- .gitignore
|-- Makefile
`-- README.md
