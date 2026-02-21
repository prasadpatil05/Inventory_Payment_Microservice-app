# Inventory Management System — Spring Boot Microservices

A full-stack Inventory & Order Management System built with **Java Spring Boot** microservices, **Redis** for storage and event streaming, and **React.js** for the frontend.

---

## Architecture

```
┌─────────────────────────────────────────────────────────┐
│                  React Frontend (3000)                   │
│         Products | Create Product | Checkout            │
└────────────┬────────────────────────┬───────────────────┘
             │ REST                   │ REST
             ▼                        ▼
┌────────────────────┐    ┌────────────────────────┐
│  Inventory Service │    │   Payment Service       │
│   (Port 8000)      │    │   (Port 8001)           │
│                    │    │                         │
│  GET  /products    │◄───│  (fetches product price)│
│  POST /products    │    │  POST /orders           │
│  GET  /products/id │    │  GET  /orders/id        │
│  DELETE /products/ │    │                         │
└────────┬───────────┘    └──────────┬──────────────┘
         │                           │
         │   Redis Streams           │
         │  ┌────────────────────┐   │
         └──► order_completed    ◄───┘   (payment publishes after 5s)
             │ refund_order      │
             └────────────────────┘
                  Redis Cloud
```

**Flow:**
1. User places order → Payment Service creates order (status: `pending`)
2. After 5 seconds (background task) → status becomes `completed`, event published to `order_completed` stream
3. Inventory Service consumes event → decrements product stock
4. If product not found → publishes to `refund_order` stream → Payment Service marks order as `refunded`

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Backend | Java 17, Spring Boot 3.2 |
| Data Store | Redis (via Spring Data Redis + Lettuce) |
| Messaging | Redis Streams |
| Frontend | React.js, Bootstrap 5 |
| Build Tool | Maven |

---

## Project Structure

```
inventory_app/
├── inventory-service/          # Spring Boot - Inventory microservice (port 8000)
│   ├── src/main/java/com/inventory/
│   │   ├── InventoryApplication.java
│   │   ├── controller/
│   │   │   └── ProductController.java      # REST endpoints
│   │   ├── model/
│   │   │   └── Product.java                # Redis Hash entity
│   │   ├── repository/
│   │   │   └── ProductRepository.java      # Spring Data Redis CRUD
│   │   ├── service/
│   │   │   ├── ProductService.java         # Business logic
│   │   │   └── OrderCompletedConsumer.java # Redis Stream consumer
│   │   └── config/
│   │       └── RedisConfig.java
│   └── src/main/resources/
│       └── application.properties
│
├── payment-service/            # Spring Boot - Payment microservice (port 8001)
│   ├── src/main/java/com/payment/
│   │   ├── PaymentApplication.java
│   │   ├── controller/
│   │   │   └── OrderController.java        # REST endpoints
│   │   ├── model/
│   │   │   ├── Order.java                  # Redis Hash entity
│   │   │   └── OrderRequest.java           # Request DTO
│   │   ├── repository/
│   │   │   └── OrderRepository.java
│   │   ├── service/
│   │   │   ├── OrderService.java           # Business logic + @Async background task
│   │   │   └── RefundOrderConsumer.java    # Redis Stream consumer
│   │   └── config/
│   │       └── PaymentConfig.java
│   └── src/main/resources/
│       └── application.properties
│
└── inventory-frontend/         # React.js Frontend (port 3000)
    └── src/
        ├── App.js
        └── components/
            ├── Products.js
            ├── ProductsCreate.js
            ├── Orders.js
            └── Wrapper.js
```

---

## Prerequisites

- Java 17+
- Maven 3.8+
- Node.js 16+ and npm
- Redis (Redis Cloud account, or local Redis instance)

---

## Configuration

### Redis Setup

Both services connect to Redis. Update credentials in `application.properties` for each service, **or** set environment variables (recommended for production):

```bash
export REDIS_HOST=your-redis-host
export REDIS_PORT=your-redis-port
export REDIS_PASSWORD=your-redis-password
```

> ⚠️ Never hardcode credentials in production. Use environment variables or a secrets manager.

---

## Running the Application

### 1. Start Inventory Service
```bash
cd inventory-service
mvn spring-boot:run
# Runs on http://localhost:8000
```

### 2. Start Payment Service
```bash
cd payment-service
mvn spring-boot:run
# Runs on http://localhost:8001
```

### 3. Start Frontend
```bash
cd inventory-frontend
npm install
npm start
# Runs on http://localhost:3000
```

---

## API Reference

### Inventory Service (port 8000)

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/products` | Get all products |
| GET | `/products/{id}` | Get product by ID |
| POST | `/products` | Create a product |
| DELETE | `/products/{id}` | Delete a product |

**Create Product — Request Body:**
```json
{
  "name": "Laptop",
  "price": 999.99,
  "quantity": 50
}
```

### Payment Service (port 8001)

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/orders` | Create a new order |
| GET | `/orders/{id}` | Get order by ID |

**Create Order — Request Body:**
```json
{
  "id": "product_id_here",
  "quantity": 2
}
```

**Order status lifecycle:** `pending` → `completed` (after 5s) | `refunded` (if product not found)

---

## Key Spring Boot Concepts Used

| Python (FastAPI) Concept | Java (Spring Boot) Equivalent |
|--------------------------|-------------------------------|
| `@app.get()` / `@app.post()` | `@GetMapping` / `@PostMapping` |
| `HashModel` (redis-om) | `@RedisHash` + `CrudRepository` |
| `CORSMiddleware` | `@CrossOrigin(origins = "*")` |
| `BackgroundTasks` | `@Async` + `ThreadPoolTaskExecutor` |
| `time.sleep()` in thread | `Thread.sleep()` in `@Async` method |
| `redis.xadd()` | `redisTemplate.opsForStream().add()` |
| `redis.xreadgroup()` | `redisTemplate.opsForStream().read()` |
| `redis.xgroup_create()` | `redisTemplate.opsForStream().createGroup()` |
| `@PostConstruct` equivalent | `@PostConstruct` (same!) |
| `while True + time.sleep(1)` | `@Scheduled(fixedDelay = 1000)` |
