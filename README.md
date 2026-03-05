# Saga Pattern Demo - Spring Boot Microservices

This project demonstrates both **Orchestration** and **Choreography** Saga patterns using Spring Boot microservices with RabbitMQ for messaging.

## Architecture Overview

The demo simulates an e-commerce order flow with three services:

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           SAGA PATTERN DEMO                                  │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  ┌──────────────┐    ┌──────────────┐    ┌──────────────────┐              │
│  │    Order     │    │   Payment    │    │    Inventory     │              │
│  │   Service    │    │   Service    │    │     Service      │              │
│  │   (8081)     │    │   (8082)     │    │     (8083)       │              │
│  └──────┬───────┘    └──────┬───────┘    └────────┬─────────┘              │
│         │                   │                      │                        │
│         └───────────────────┴──────────────────────┘                        │
│                             │                                                │
│                    ┌────────┴────────┐                                      │
│                    │    RabbitMQ     │                                      │
│                    │   (5672/15672)  │                                      │
│                    └─────────────────┘                                      │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

## Saga Patterns Explained

### 1. Orchestration Pattern
- **Central coordinator** (Order Service) manages the saga
- Uses **synchronous HTTP calls** to coordinate services
- Orchestrator handles **compensation** on failures
- Easier to understand and debug
- Single point of failure concern

### 2. Choreography Pattern
- **No central coordinator** - services react to events
- Uses **asynchronous messaging** via RabbitMQ
- Each service knows how to handle events and compensate
- More decoupled and scalable
- More complex to trace and debug

## Flow Diagrams

### Orchestration Flow (Synchronous)
```
Client -> Order Service -> Payment Service -> Inventory Service
                |              |                    |
                v              v                    v
           Create Order   Process Payment    Reserve Inventory
                |              |                    |
                |<-------------+--------------------+
                v
          Return Result (Success or Failed with Compensation)
```

### Choreography Flow (Event-Driven)
```
Client -> Order Service
              |
              v (OrderCreatedEvent)
         Payment Service
              |
              v (PaymentCompletedEvent)
         Inventory Service
              |
              v (SagaCompletedEvent or InventoryFailedEvent)
         Order Service (Updates final status)
```

## Prerequisites

- Java 17+
- Maven 3.6+
- Docker and Docker Compose

## Quick Start

### 1. Start RabbitMQ

```bash
cd saga-pattern-demo
docker-compose up -d
```

RabbitMQ Management UI: http://localhost:15672 (guest/guest)

### 2. Build the Project

```bash
mvn clean install
```

### 3. Start All Services

Open 3 terminals and run each service:

**Terminal 1 - Order Service:**
```bash
cd order-service
mvn spring-boot:run
```

**Terminal 2 - Payment Service:**
```bash
cd payment-service
mvn spring-boot:run
```

**Terminal 3 - Inventory Service:**
```bash
cd inventory-service
mvn spring-boot:run
```

## Testing the Saga

### Test Orchestration Pattern

**Success Scenario:**
```bash
curl -X POST http://localhost:8081/api/orders/orchestration \
  -H "Content-Type: application/json" \
  -d '{
    "productId": "PROD-001",
    "quantity": 2,
    "amount": 99.99,
    "customerId": "CUST-001",
    "simulatePaymentFailure": false,
    "simulateInventoryFailure": false
  }'
```

**Payment Failure Scenario:**
```bash
curl -X POST http://localhost:8081/api/orders/orchestration \
  -H "Content-Type: application/json" \
  -d '{
    "productId": "PROD-001",
    "quantity": 2,
    "amount": 99.99,
    "customerId": "CUST-001",
    "simulatePaymentFailure": true,
    "simulateInventoryFailure": false
  }'
```

**Inventory Failure with Compensation:**
```bash
curl -X POST http://localhost:8081/api/orders/orchestration \
  -H "Content-Type: application/json" \
  -d '{
    "productId": "PROD-001",
    "quantity": 2,
    "amount": 99.99,
    "customerId": "CUST-001",
    "simulatePaymentFailure": false,
    "simulateInventoryFailure": true
  }'
```

### Test Choreography Pattern

**Success Scenario:**
```bash
curl -X POST http://localhost:8081/api/orders/choreography \
  -H "Content-Type: application/json" \
  -d '{
    "productId": "PROD-001",
    "quantity": 2,
    "amount": 99.99,
    "customerId": "CUST-001",
    "simulatePaymentFailure": false,
    "simulateInventoryFailure": false
  }'
```

**Payment Failure Scenario:**
```bash
curl -X POST http://localhost:8081/api/orders/choreography \
  -H "Content-Type: application/json" \
  -d '{
    "productId": "PROD-001",
    "quantity": 2,
    "amount": 99.99,
    "customerId": "CUST-001",
    "simulatePaymentFailure": true,
    "simulateInventoryFailure": false
  }'
```

**Inventory Failure with Compensation:**
```bash
curl -X POST http://localhost:8081/api/orders/choreography \
  -H "Content-Type: application/json" \
  -d '{
    "productId": "PROD-001",
    "quantity": 2,
    "amount": 99.99,
    "customerId": "CUST-001",
    "simulatePaymentFailure": false,
    "simulateInventoryFailure": true
  }'
```

### Check Order Status

```bash
# Get specific order
curl http://localhost:8081/api/orders/{orderId}

# Get all orders
curl http://localhost:8081/api/orders
```

## Service Endpoints

### Order Service (Port 8081)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/orders/orchestration | Create order using orchestration pattern |
| POST | /api/orders/choreography | Create order using choreography pattern |
| GET | /api/orders/{orderId} | Get order by ID |
| GET | /api/orders | Get all orders |

### Payment Service (Port 8082)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/payments/process | Process payment |
| POST | /api/payments/refund/{paymentId} | Refund payment |
| GET | /api/payments/{paymentId} | Get payment by ID |

### Inventory Service (Port 8083)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/inventory/reserve | Reserve inventory |
| POST | /api/inventory/release/{reservationId} | Release inventory |
| GET | /api/inventory/{reservationId} | Get reservation by ID |

## H2 Database Consoles

Each service has an H2 console for debugging:
- Order Service: http://localhost:8081/h2-console (JDBC URL: `jdbc:h2:mem:orderdb`)
- Payment Service: http://localhost:8082/h2-console (JDBC URL: `jdbc:h2:mem:paymentdb`)
- Inventory Service: http://localhost:8083/h2-console (JDBC URL: `jdbc:h2:mem:inventorydb`)

## RabbitMQ Configuration

### Exchange
- `saga.exchange` (Topic Exchange)

### Queues
- `order.queue` - Order Service listens for saga completion/failure
- `payment.queue` - Payment Service listens for order created and inventory failed
- `inventory.queue` - Inventory Service listens for payment completed

### Routing Keys
- `order.created` - New order created
- `payment.completed` - Payment processed successfully
- `payment.failed` - Payment failed
- `payment.refunded` - Payment refunded (compensation)
- `inventory.reserved` - Inventory reserved
- `inventory.failed` - Inventory reservation failed
- `saga.completed` - Saga completed successfully

## Project Structure

```
saga-pattern-demo/
├── docker-compose.yml              # RabbitMQ setup
├── pom.xml                         # Parent POM
├── common/                         # Shared module
│   ├── pom.xml
│   └── src/main/java/.../common/
│       ├── dto/                    # Request/Response DTOs
│       ├── events/                 # Saga events
│       └── enums/                  # Status enums
├── order-service/                  # Order + Orchestrator
│   ├── pom.xml
│   └── src/main/java/.../order/
│       ├── controller/
│       ├── service/
│       ├── saga/                   # SagaOrchestrator
│       ├── listener/               # Event listener
│       ├── entity/
│       └── repository/
├── payment-service/
│   ├── pom.xml
│   └── src/main/java/.../payment/
│       ├── controller/
│       ├── service/
│       ├── listener/
│       ├── entity/
│       └── repository/
└── inventory-service/
    ├── pom.xml
    └── src/main/java/.../inventory/
        ├── controller/
        ├── service/
        ├── listener/
        ├── entity/
        └── repository/
```

## Key Concepts Demonstrated

1. **Distributed Transactions** - No 2PC, using saga pattern instead
2. **Compensation** - Rolling back changes when later steps fail
3. **Event-Driven Architecture** - Services communicate via events
4. **Loose Coupling** - Services don't directly depend on each other
5. **Eventual Consistency** - System becomes consistent over time

## Comparison: Orchestration vs Choreography

| Aspect | Orchestration | Choreography |
|--------|---------------|--------------|
| Coordination | Central orchestrator | No coordinator |
| Coupling | Orchestrator knows all services | Services know only events |
| Complexity | Simpler to understand | More complex to trace |
| Scalability | Single point coordination | Highly scalable |
| Failure Handling | Centralized | Distributed |
| Debugging | Easier | Harder (need distributed tracing) |

## Technology Stack

- **Spring Boot 3.2.x** - Microservices framework
- **Spring AMQP** - RabbitMQ integration
- **Spring Data JPA** - Data persistence
- **H2 Database** - In-memory database
- **RabbitMQ** - Message broker
- **Lombok** - Boilerplate reduction
- **Docker Compose** - Container orchestration

## License

This project is for educational purposes.
