# Brillo Nail Lounge - Backend Architecture

## Overview

Brillo Nail Lounge is a nail salon/spa booking platform built with **Java 21**, **Spring Boot 3.2.1**, and **Kubernetes**. The backend consists of four independent microservices, each with its own PostgreSQL database, communicating through a shared NGINX Ingress Controller.

**Tech Stack:** Java 21 | Spring Boot 3.2.1 | Maven | Docker | Kubernetes | PostgreSQL 15

---

## Mermaid Architecture Diagram

```mermaid
graph TB
    subgraph External["External Clients"]
        Client["Web / Mobile App"]
    end

    subgraph Ingress["API Gateway Layer"]
        NGINX["NGINX Ingress Controller"]
    end

    subgraph Services["Microservices Layer"]
        Auth["auth-service<br/>Port 8081"]
        Catalog["catalog-service<br/>Port 8082"]
        Booking["booking-service<br/>Port 8083"]
        Testimonial["testimonial-service<br/>Port 8084"]
    end

    subgraph Databases["Data Layer (PostgreSQL 15)"]
        AuthDB[("auth_db")]
        CatalogDB[("catalog_db")]
        BookingDB[("booking_db")]
        TestimonialDB[("testimonial_db")]
    end

    subgraph Infra["Infrastructure"]
        Adminer["Adminer<br/>Port 8080"]
        SonarQube["SonarQube<br/>Code Quality"]
    end

    Client -->|"HTTP/HTTPS"| NGINX
    NGINX -->|"/auth/**"| Auth
    NGINX -->|"/catalog/**"| Catalog
    NGINX -->|"/bookings/**"| Booking
    NGINX -->|"/testimonials/**"| Testimonial

    Auth -->|"JPA"| AuthDB
    Catalog -->|"JPA"| CatalogDB
    Booking -->|"JPA"| BookingDB
    Testimonial -->|"JPA"| TestimonialDB

    AuthDB --> PG[("PostgreSQL 15<br/>Single Instance")]
    CatalogDB --> PG
    BookingDB --> PG
    TestimonialDB --> PG
    PG --> Adminer

    Auth -.->|"Google OAuth2"| Google["Google Auth Provider"]
    SonarQube -.->|"Static Analysis"| Services
```

---

## ASCII Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────┐
│                      External Clients (Web / Mobile)                │
└─────────────────────────────────┬───────────────────────────────────┘
                                  │
                                  ▼
┌─────────────────────────────────────────────────────────────────────┐
│                     NGINX Ingress Controller                        │
│               (Routes traffic by path prefix)                       │
└───┬───────────────┬───────────────┬───────────────┬─────────────────┘
    │               │               │               │
    ▼               ▼               ▼               ▼
┌────────┐   ┌────────────┐  ┌────────────┐  ┌────────────┐
│ /auth  │   │ /catalog   │  │ /bookings  │  │ /testi-    │
│        │   │            │  │            │  │ monials    │
└───┬────┘   └─────┬──────┘  └─────┬──────┘  └─────┬──────┘
    │              │               │               │
    ▼              ▼               ▼               ▼
┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐
│  auth-   │ │ catalog- │ │ booking- │ │testi-    │
│  service │ │ service  │ │ service  │ │monial-   │
│  (8081)  │ │ (8082)   │ │ (8083)   │ │service   │
│          │ │          │ │          │ │(8084)    │
│ Security │ │ Data     │ │ Booking  │ │          │
│ OAuth2   │ │ Seeder   │ │ CRUD     │ │ Seed     │
│ JWT      │ │          │ │          │ │ Data     │
└────┬─────┘ └────┬─────┘ └────┬─────┘ └────┬─────┘
     │             │             │             │
     ▼             ▼             ▼             ▼
┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐
│ auth_db  │ │catalog_  │ │booking_  │ │testi-    │
│          │ │   db     │ │   db     │ │monial_db │
└────┬─────┘ └────┬─────┘ └────┬─────┘ └────┬─────┘
     │             │             │             │
     └─────────────┴──────┬──────┴─────────────┘
                          │
                          ▼
              ┌─────────────────────┐
              │    PostgreSQL 15     │
              │  (Single Instance,   │
              │   4 Databases)       │
              └──────────┬──────────┘
                         │
                         ▼
              ┌─────────────────────┐
              │      Adminer        │
              │   DB Management     │
              │    (Port 8080)      │
              └─────────────────────┘
```

---

## Service Details

| Service | Port | Database | Purpose | Key Features |
|---------|------|----------|---------|--------------|
| **auth-service** | 8081 | auth_db | User authentication & authorization | Google OAuth2, JWT tokens, Spring Security |
| **catalog-service** | 8082 | catalog_db | Service catalog management | Categories with nested services, data seeder |
| **booking-service** | 8083 | booking_db | Booking/reservation management | CRUD operations, status tracking |
| **testimonial-service** | 8084 | testimonial_db | Customer reviews & testimonials | Ratings, data seeder |

---

## API Endpoints

### auth-service (Port 8081)

| Method | Path | Description |
|--------|------|-------------|
| POST | `/auth/register` | Register a new user |
| POST | `/auth/login` | Login with email/password, returns JWT token |
| GET | `/auth/me` | Get current user from Bearer token |

### catalog-service (Port 8082)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/catalog/categories` | List all service categories |
| GET | `/api/catalog/services` | List all services |
| GET | `/api/catalog/services/{id}` | Get service by ID |

### booking-service (Port 8083)

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/bookings` | Create a new booking |
| GET | `/api/bookings` | List all bookings (filter by `?userId=`) |
| DELETE | `/api/bookings/{id}` | Cancel a booking |

### testimonial-service (Port 8084)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/testimonials` | List all testimonials |
| POST | `/api/testimonials` | Create a new testimonial |

---

## Database Schema

### auth_db

```sql
users
├── id            BIGINT (PK)
├── email         VARCHAR
├── password      VARCHAR
├── name          VARCHAR
└── role          VARCHAR
```

### catalog_db

```sql
categories
├── id            BIGINT (PK)
├── name          VARCHAR
├── description   TEXT
└── image_url     VARCHAR

services
├── id               BIGINT (PK)
├── name             VARCHAR
├── description      TEXT
├── price            DECIMAL
├── duration_minutes INT
├── image_url        VARCHAR
└── category_id      BIGINT (FK → categories.id)
```

### booking_db

```sql
bookings
├── id            BIGINT (PK)
├── user_id       BIGINT (references auth_db users)
├── service_id    BIGINT (references catalog_db services)
├── booking_time  TIMESTAMP
└── status        VARCHAR (CONFIRMED, CANCELLED)
```

### testimonial_db

```sql
testimonials
├── id            BIGINT (PK)
├── username      VARCHAR
├── content       TEXT
├── rating        INT
└── created_date  DATE
```

---

## Communication Patterns

### Current Architecture

- **No inter-service communication** - Services are fully independent
- **No message queues** - Purely synchronous REST API calls
- **No service discovery** - Static routing via NGINX Ingress
- **Frontend orchestration** - Client app calls multiple services independently

### Data Relationships (Logical, Not Enforced)

```
auth-service.users.id ←──── booking-service.bookings.user_id
catalog-service.services.id ←── booking-service.bookings.service_id
```

> **Note:** These foreign key-like references are stored as plain `Long` values and are **not validated** at the code level. A future API gateway or BFF (Backend For Frontend) would orchestrate cross-service data enrichment.

---

## Infrastructure Components

| Component | Purpose | Port |
|-----------|---------|------|
| **NGINX Ingress** | API Gateway, reverse proxy, routing | 80/443 |
| **PostgreSQL 15** | Primary relational database | 5432 |
| **Adminer** | Database management UI | 8080 |
| **SonarQube** | Static code analysis | - |
| **JaCoCo** | Code coverage reports | - |

---

## Kubernetes Deployment

- **Container Images:** `ghcr.io/brillo-nail-lounge/<service>:latest`
- **Volume:** `emptyDir` (dev only - needs PersistentVolumeClaim for production)
- **Environment Variables:**
  - `SPRING_DATASOURCE_URL`
  - `SPRING_DATASOURCE_PASSWORD`
  - `GOOGLE_CLIENT_ID`
  - `GOOGLE_CLIENT_SECRET`

---

## Architecture Notes

### Strengths

- ✅ Database-per-service pattern (proper microservice isolation)
- ✅ Each service is independently deployable
- ✅ API documentation via SpringDoc OpenAPI (Swagger UI)
- ✅ Docker multi-stage builds for optimized images

### Areas for Improvement

- ⚠️ Mock JWT tokens (not cryptographically signed)
- ⚠️ Plaintext password storage (needs BCrypt)
- ⚠️ No caching layer (Redis)
- ⚠️ No message queue for async processing (Kafka/RabbitMQ)
- ⚠️ No service discovery (Eureka/Consul)
- ⚠️ No circuit breaker pattern (Resilience4j)
- ⚠️ No distributed tracing (Jaeger/Zipkin)
- ⚠️ Single PostgreSQL instance (separate instances recommended for production)
- ⚠️ `emptyDir` volumes (no data persistence across pod restarts)
