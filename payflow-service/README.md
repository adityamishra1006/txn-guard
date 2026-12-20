# 💳 PayFlow - Digital Wallet & Payment Platform

A production-style **Digital Wallet & Payment Platform** built using **Spring Boot** and **Angular**, implementing real-world fintech concepts such as **Double-Entry Ledger Accounting**, **JWT Authentication**, **Optimistic Locking**, **Idempotency**, **Redis Caching**, **Transactional Outbox Pattern**, and **Apache Kafka**.

The project is being developed incrementally following a production-inspired roadmap where each phase focuses on solving real engineering problems found in modern payment systems.

---

## 🚀 Features

### Authentication & Authorization

- JWT-based stateless authentication
- Spring Security with custom `JwtAuthFilter`
- Role-based authorization (`USER`, `MERCHANT`, `ADMIN`)
- Password encryption using BCrypt
- Resource ownership validation

---

### Wallet Management

- Automatic wallet creation during registration
- Wallet balance management
- Currency support
- Account overview dashboard

---

### Transaction Management

- Wallet Top-up
- Peer-to-Peer Transfers
- Merchant Payments
- Transaction History
- Transaction Filtering & Pagination

---

### Financial Integrity

- Double-entry ledger accounting
- BigDecimal precision for all monetary values
- Database-level constraints
- Flyway database versioning
- Complete audit trail for every financial transaction

---

### Reliability & Concurrency

- Optimistic Locking using `@Version`
- Automatic retries using Spring Retry
- True Idempotency using client-generated keys
- SHA-256 request hash validation
- Duplicate transaction prevention

---

### Distributed Systems

- Apache Kafka integration
- Transactional Outbox Pattern
- Scheduled Outbox Poller
- Reliable asynchronous event publishing
- At-Least-Once message delivery
- Event persistence before publishing

---

### Performance

- Redis caching for wallet balance
- Cache eviction after write operations
- Redis-backed rate limiting
- Optimized database queries

---

### Exception Handling

- Global Exception Handler
- Consistent API responses
- Proper HTTP status codes
- Validation error handling

---

## 🏗 Architecture

```
                Angular Frontend
                        │
                 REST APIs (JWT)
                        │
               Spring Boot Backend
                        │
    ┌──────────────┬──────────────┬─────────────┐
    │              │              │             │
 PostgreSQL      Redis         Kafka       Scheduler
    │              │              ▲             │
    │              │              │             │
    └──────────── Outbox Events ────────────────┘
```

---

## 🛠 Tech Stack

### Backend

- Java 21
- Spring Boot
- Spring Security
- Spring Data JPA
- Hibernate
- Spring Retry
- Maven

### Frontend

- Angular 21
- TypeScript
- RxJS
- Angular Signals
- Reactive Forms
- Tailwind CSS
- Vite

### Database

- PostgreSQL
- Flyway

### Distributed Systems

- Apache Kafka
- Transactional Outbox Pattern

### Caching

- Redis

### Tools

- Docker
- Postman
- IntelliJ IDEA
- VS Code
- Git
- GitHub
- Swagger/OpenAPI

---

# Core Engineering Features

## Double Entry Ledger

Instead of directly updating wallet balances, every financial transaction creates corresponding debit and credit ledger entries, providing mathematically verifiable financial records similar to real banking systems.

---

## Optimistic Locking

Concurrent wallet updates are protected using JPA optimistic locking.

If multiple users try updating the same wallet simultaneously:

- one succeeds
- conflicting transactions retry automatically
- lost updates are prevented

---

## Idempotency

Client-generated idempotency keys ensure duplicate network retries never create duplicate financial transactions.

Implemented using:

- SHA-256 request hashing
- Cached response replay
- Payload mismatch detection

---

## Redis Caching

Wallet balances are cached in Redis.

- Faster balance retrieval
- Automatic cache invalidation
- Reduced database load

---

## Transactional Outbox Pattern

Instead of publishing Kafka events directly inside the business transaction:

1. Business transaction commits.
2. Event is stored in `outbox_events`.
3. Scheduler polls pending events.
4. Events are published to Kafka.
5. Status updates to `PUBLISHED`.

This guarantees reliable event delivery even when Kafka is temporarily unavailable.

---

## Apache Kafka

Kafka is used for asynchronous communication between services.

Current events:

- Wallet Top-up
- Transaction Events

---

# Database

Main Tables

- users
- wallets
- transactions
- ledger_entries
- idempotency_keys
- outbox_events

---

# API Documentation

Swagger UI

```
http://localhost:8080/swagger-ui/index.html
```

---

# Running the Project

## Prerequisites

- Java 21
- Node.js
- PostgreSQL
- Redis
- Apache Kafka
- Maven

---

### Clone Repository

```bash
git clone https://github.com/<your-username>/payflow.git
cd payflow
```

---

### Start PostgreSQL

```bash
sudo service postgresql start
```

---

### Start Redis

```bash
sudo service redis-server start
```

---

### Start Kafka

```bash
cd kafka_2.13-4.1.1

bin/kafka-server-start.sh config/server.properties
```

---

### Run Backend

```bash
./mvnw spring-boot:run
```

---

### Run Frontend

```bash
npm install
npm start
```

---

# Project Structure

```
payflow
│
├── backend
│   ├── auth
│   ├── wallet
│   ├── transaction
│   ├── ledger
│   ├── outbox
│   ├── kafka
│   ├── config
│   ├── security
│   └── exception
│
├── frontend
│   ├── auth
│   ├── wallet
│   ├── transactions
│   ├── shared
│   └── core
│
└── database
    └── flyway migrations
```

---

# Current Project Status

## ✅ Completed

- User Registration
- Login
- JWT Authentication
- Role-Based Authorization
- Wallet Creation
- Wallet Dashboard
- Wallet Top-up
- Peer-to-Peer Transfers
- Merchant Payments
- Transaction History
- Double Entry Ledger
- Optimistic Locking
- Automatic Retry
- Idempotency
- Redis Caching
- Transactional Outbox Pattern
- Apache Kafka Integration
- Flyway Database Migrations
- Global Exception Handling
- Responsive Angular UI

---

## 🚧 In Progress

- Monitoring & Observability
- Prometheus Metrics
- Grafana Dashboards
- Correlation ID Logging
- Advanced Analytics
- Docker Compose Deployment

---

# Future Enhancements

- Microservices Architecture
- API Gateway
- Service Discovery
- Distributed Tracing
- Notification Service
- Email Service
- Fraud Detection
- Payment Gateway Integration
- Kubernetes Deployment
- CI/CD Pipeline
- AWS Deployment

---

# Learning Outcomes

This project demonstrates practical implementation of several production-level backend engineering concepts:

- Secure Authentication
- Financial Transaction Processing
- Database Design
- ACID Transactions
- Distributed Systems
- Event-Driven Architecture
- Concurrency Control
- Reliability Patterns
- Caching Strategies
- Clean Architecture
- REST API Design

---

# License

This project is built for learning and portfolio purposes and demonstrates production-inspired software engineering practices for modern fintech applications.
