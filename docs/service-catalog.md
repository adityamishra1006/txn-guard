
# TxnGuard – Service Catalog

## 1. Project Overview

TxnGuard is an independent, event-driven, real-time fraud detection platform designed to analyze financial transactions, identify suspicious behavior, calculate fraud risk scores, and generate fraud alerts.

The platform uses a microservices architecture with Kafka-based asynchronous communication.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2 |
| API Gateway | Spring Cloud Gateway |
| Authentication | Spring Security, JWT RS256 |
| Messaging | Apache Kafka 4.1.1 |
| Stream Processing | Kafka Streams |
| Cache | Redis 7 |
| Databases | PostgreSQL 18 |
| ML Service | Python 3.11, FastAPI, XGBoost |
| Frontend | Angular |
| Monitoring | Prometheus, Grafana |
| Distributed Tracing | OpenTelemetry, Jaeger |
| Containerization | Docker, Docker Compose |
| Build Tool | Maven |

## 3. Application Services

| Service | Port | Responsibility |
|---|---:|---|
| API Gateway | 8080 | Routing, authentication enforcement and rate limiting |
| Auth Service | 8081 | Authentication, JWT issuance and user management |
| Ingestion Service | 8082 | Consumes raw transactions, validates and deduplicates events, and publishes validated or failed messages |
| Rules Engine | 8083 | Real-time fraud rule evaluation |
| Decision Service | 8084 | Combines rule score and ML probability |
| Alert Service | 8085 | Fraud alert creation and resolution |
| Query Service | 8086 | Read APIs and dashboard data |
| ML Scoring Service | 8090 | Machine learning-based fraud probability |
| Angular Dashboard | 4200 | Analyst dashboard |

## 4. Transaction Processing Flow

1. Transaction producers, such as PayFlow, publish incoming transactions to the `transactions.raw` Kafka topic.
2. Ingestion Service consumes events from `transactions.raw`.
3. Ingestion Service validates each transaction against the shared JSON Schema contract.
4. Ingestion Service deduplicates transactions using `txnId`.
5. Valid transactions are published to `transactions.validated`, keyed by `sourceAccountId`.
6. Invalid or unprocessable messages are published to `transactions.dlq` with original Kafka metadata and original payload.
7. Rules Engine consumes validated transactions and evaluates fraud rules.
8. Rules Engine publishes evaluated results to `transactions.rules-evaluated`.
9. Decision Service combines rule scores and ML probability to calculate the final fraud score.
10. Alert Service creates alerts for REVIEW and BLOCK decisions.
11. Query Service updates read models.
12. Analysts access transaction and alert information through the dashboard.

## 5. Kafka Topics

| Topic | Purpose |
|---|---|
| transactions.raw | Incoming transactions from producers |
| transactions.validated | Schema-valid and deduplicated transactions |
| transactions.rules-evaluated | Fraud rule evaluation results |
| transactions.decisions | Final fraud decisions |
| alerts.events | Alert lifecycle events |
| transactions.dlq | Invalid or unprocessable messages |

Configuration:

- Partitions: 3
- Replication factor: 1 (local development)
- Decision and alert event retention: Infinite

## 6. Database Ownership

| Database | Owner | Purpose |
|---|---|---|
| fraude_auth_db | Auth Service | Authentication and users |
| decision_db | Decision Service | Fraud decisions and outbox |
| alert_db | Alert Service | Alerts, notes and outbox |
| query_db | Query Service | Read models and dashboard queries |

Redis is used for short-lived state and caching, with service-specific key prefixes.

## 7. Fraud Detection Rules

Planned rules include:

- HIGH_VALUE
- HIGH_RISK_COUNTRY
- VELOCITY_COUNT
- VELOCITY_AMOUNT
- COUNTRY_CHANGE
- AMOUNT_SPIKE
- NEW_BENEFICIARY_HIGH_VALUE
- STRUCTURING

Unknown country codes such as `ZZ` represent unknown or unavailable country information. They must not be treated as real countries or automatically classified as high-risk countries.

## 8. Decision Strategy

The final score is calculated using:

`finalScore = (0.5 × ruleScore) + (0.5 × ML Probability × 100)`

| Score | Decision |
|---|---|
| Below 40 | APPROVE |
| 40–74 | REVIEW |
| 75 and above | BLOCK |

A configurable hard override can block transactions matching HIGH_RISK_COUNTRY and HIGH_VALUE together.

If ML scoring is unavailable or exceeds the configured latency threshold, the system falls back to rules-only scoring.

## 9. Monitoring and Observability

- Prometheus collects application metrics.
- Grafana visualizes system metrics.
- OpenTelemetry provides distributed tracing instrumentation.
- Jaeger stores and visualizes traces.
- Spring Boot Actuator exposes health and metrics endpoints.

## 10. Development Principles

- Independent microservices.
- Event-driven communication.
- Kafka-first transaction ingestion.
- At-least-once message delivery.
- Idempotent transaction processing using txnId.
- Database ownership per service.
- Environment-based configuration.
- No secrets committed to Git.
- JSON Schema-based event contracts.
- Original Kafka metadata and payload retained for failed messages.
- Unknown country codes must not trigger country-based fraud rules.
- Automated testing and CI pipelines.
