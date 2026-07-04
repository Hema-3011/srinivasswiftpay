# SwiftPay - Quick Start Guide for Reviewers

This guide helps you quickly set up and review the SwiftPay implementation.

## Prerequisites

- Docker & Docker Compose
- Git
- A web browser (for Swagger UI)

## 5-Minute Setup

### 1. Start the Entire System

```bash
# Navigate to project directory
cd SwiftPay

# Start all services (infrastructure + applications)
docker-compose up -d

# Wait for services to be healthy (30-60 seconds)
docker-compose ps
```

### 2. Verify Services are Running

```bash
# Check all services are healthy
docker-compose ps

# View logs if needed
docker-compose logs -f transaction-gateway
```

Expected output: All services should show "healthy" status.

### 3. Test the Payment API

```bash
# Create a test payment
curl -X POST http://localhost:8081/api/v1/payments \
  -H "Content-Type: application/json" \
  -d '{
    "transactionId": "REVIEW-TEST-001",
    "senderId": 1,
    "receiverId": 2,
    "amount": 100.00,
    "currency": "USD",
    "description": "Review test payment"
  }'
```

Expected response:
```json
{
  "transactionId": "REVIEW-TEST-001",
  "senderId": 1,
  "receiverId": 2,
  "amount": 100.00,
  "currency": "USD",
  "status": "PENDING",
  "reference": "TXN-XXXXXXXX"
}
```

### 4. Check Payment Status

```bash
curl http://localhost:8081/api/v1/payments/REVIEW-TEST-001
```

### 5. View API Documentation

Open in your browser:
- Transaction Gateway: http://localhost:8081/api/swagger-ui.html
- Ledger Service: http://localhost:8082/api/swagger-ui.html

### 6. View Transaction History

```bash
curl http://localhost:8082/api/v1/transactions/history/1?page=0&size=10
```

## Key Features to Verify

### 1. Idempotency
```bash
# Send the same request twice
curl -X POST http://localhost:8081/api/v1/payments \
  -H "Content-Type: application/json" \
  -d '{"transactionId": "REVIEW-TEST-002", "senderId": 1, "receiverId": 2, "amount": 50.00, "currency": "USD"}'

# Send again - should return same result, no duplicate transaction
curl -X POST http://localhost:8081/api/v1/payments \
  -H "Content-Type: application/json" \
  -d '{"transactionId": "REVIEW-TEST-002", "senderId": 1, "receiverId": 2, "amount": 50.00, "currency": "USD"}'
```

### 2. Insufficient Funds
```bash
# Try to transfer more than balance
curl -X POST http://localhost:8081/api/v1/payments \
  -H "Content-Type: application/json" \
  -d '{"transactionId": "REVIEW-TEST-003", "senderId": 1, "receiverId": 2, "amount": 999999.00, "currency": "USD"}'
```

Expected: 400 Bad Request with "Insufficient balance" message.

### 3. Error Handling
```bash
# Invalid request (missing fields)
curl -X POST http://localhost:8081/api/v1/payments \
  -H "Content-Type: application/json" \
  -d '{"transactionId": "REVIEW-TEST-004"}'
```

Expected: 400 Bad Request with validation errors.

## Running Tests

```bash
# Run all tests
mvn clean verify

# Run only unit tests
mvn test

# Run only integration tests
mvn verify -Pintegration-test
```

## Stopping the System

```bash
# Stop all services
docker-compose down

# Stop and remove volumes (clean slate)
docker-compose down -v
```

## Architecture Overview

```
┌─────────────┐
│   Client    │
└──────┬──────┘
       │
       │ HTTP POST /v1/payments
       ▼
┌─────────────────┐
│ Transaction     │
│ Gateway (8081)  │
│ - Redis Check   │
│ - DB Save       │
│ - Kafka Emit    │
└──────┬──────────┘
       │
       │ PaymentInitiated
       ▼
┌─────────────────┐
│ Ledger Service  │
│ (8082)          │
│ - Consume Event │
│ - Debit/Credit  │
│ - DB Update     │
│ - Kafka Emit    │
└──────┬──────────┘
       │
       │ PaymentCompleted
       ├─────────────────┐
       ▼                 ▼
┌─────────────────┐ ┌──────────────┐
│ Analytics Worker│ │ Client       │
│ - Store Data    │ └──────────────┘
└─────────────────┘
```

## Project Structure

```
SwiftPay/
├── swiftpay-common/          # Shared entities & DTOs
├── transaction-gateway/      # REST API service
├── ledger-service/          # Transaction processing
├── analytics-worker/        # Analytics & reporting
├── k8s/                      # Kubernetes manifests
├── load-test/                # Load testing scripts
├── docker-compose.yml        # Local development
├── README.md                 # Full documentation
├── SUBMISSION_CRITERIA.md   # Compliance checklist
└── QUICKSTART.md             # This file
```

## Troubleshooting

**Services won't start:**
```bash
# Check logs
docker-compose logs

# Restart services
docker-compose restart
```

**Port conflicts:**
```bash
# Check what's using ports
netstat -ano | findstr :8081
netstat -ano | findstr :5432
```

**Database connection issues:**
```bash
# Check PostgreSQL is healthy
docker-compose ps postgres
docker-compose logs postgres
```

## Next Steps

1. Review `SUBMISSION_CRITERIA.md` for compliance details
2. Explore `README.md` for comprehensive documentation
3. Review `CONTRIBUTING.md` for development guidelines
4. Check integration tests in `src/test/java/`

## Support

For issues or questions, please refer to the main README.md or create an issue in the repository.
