# Brillo Nail Lounge - Backend Architecture

## Overview

Brillo Nail Lounge is a nail salon/spa booking platform built with **Java 21**, **Spring Boot 3.2.1**, and **Kubernetes**. The backend is a set of independent microservices behind a Spring Cloud Gateway. Clients (customer Android/iOS apps and the Brillo Staff tablet apps) use a single base URL served by **gateway-service** on port **3000**.

**Tech Stack:** Java 21 | Spring Boot 3.2.1 | Spring Cloud Gateway | Maven | Docker | Kubernetes | PostgreSQL 16 | Flyway (staff-service)

---

## Architecture Diagram

```mermaid
graph TB
    subgraph External["External Clients"]
        Customer["Customer Android / iOS"]
        Staff["Brillo Staff Android / iPad"]
    end

    subgraph Gateway["gateway-service :3000"]
        GW["Spring Cloud Gateway<br/>CORS + path routing"]
    end

    subgraph Services["Microservices Layer"]
        Auth["auth-service<br/>:8081"]
        Catalog["catalog-service<br/>:8082"]
        Booking["booking-service<br/>:8083"]
        Testimonial["testimonial-service<br/>:8084"]
        StaffSvc["staff-service<br/>:8085"]
    end

    subgraph Databases["Data Layer (PostgreSQL 16)"]
        AuthDB[("auth_db")]
        CatalogDB[("catalog_db")]
        BookingDB[("booking_db")]
        TestimonialDB[("testimonial_db")]
        StaffDB[("staff_db (reserved)")]
    end

    Customer -->|"HTTP/HTTPS"| GW
    Staff -->|"HTTP/HTTPS"| GW

    GW -->|"/api/auth/**, /api/profile,<br/>/api/loyalty, /api/account"| Auth
    GW -->|"/api/services/**, /api/catalog/**"| Catalog
    GW -->|"/api/bookings/**, /api/treatments/**"| Booking
    GW -->|"/api/testimonials/**"| Testimonial
    GW -->|"/api/staff/**"| StaffSvc

    Auth -->|"JPA"| AuthDB
    Catalog -->|"JPA"| CatalogDB
    Booking -->|"JPA"| BookingDB
    StaffSvc -->|"JPA + Flyway"| BookingDB
    Testimonial -->|"JPA"| TestimonialDB
```

In Kubernetes, NGINX Ingress sends `/api/*` to `gateway-service`, which fans out to the individual services. In local development and Docker Compose, clients talk to `gateway-service` directly on port 3000.

---

## Service Details

| Service | Port | Database | Purpose | Key Features |
|---------|------|----------|---------|--------------|
| **gateway-service** | 3000 | - | Single client API entry point | Spring Cloud Gateway routes, CORS, `/actuator/health` |
| **auth-service** | 8081 | auth_db | Customer authentication & profile | Register/login (BCrypt + JWT), Google (Android) & Apple (iOS) social sign-in, `/api/auth/me`, profile, loyalty, account deletion, demo seed |
| **catalog-service** | 8082 | catalog_db | Service catalog | Service list/detail, categories, demo seed |
| **booking-service** | 8083 | booking_db | Customer bookings & treatments | Create/cancel/list bookings, upcoming bookings, treatments/invoices, customer snapshots |
| **testimonial-service** | 8084 | testimonial_db | Customer reviews & testimonials | List/create testimonials |
| **staff-service** | 8085 | booking_db (shared) | Staff tablet APIs | Device enrollment + PIN unlock, staff RBAC, front-desk queue, manual payments/discounts/refunds, audit log, SSE events, Flyway migrations |

> **Shared database note (v1):** `staff-service` shares `booking_db` with `booking-service` so the front-desk workflow and customer-visible booking status stay in sync. Staff owns its own tables (`staff_accounts`, `devices`, `staff_pins`, `staff_sessions`, `audit_log`, `payments`, `refunds`, `booking_discounts`) and manages the shared `bookings` columns through its Flyway migration `V1__staff_schema.sql`. `booking-service` keeps Hibernate `ddl-auto=update` on the same schema. `staff_db` in `init.sql` is reserved for a future split.

---

## API Endpoints (via gateway on port 3000)

### auth-service

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/auth/register` | Register a customer account |
| POST | `/api/auth/login` | Login with email/password, returns customer JWT |
| POST | `/api/auth/oauth/google` | Sign in with Google using a verified ID token (`{ idToken, nonce? }`); used by the Android app |
| POST | `/api/auth/oauth/apple` | Sign in with Apple using a native ID token (`{ idToken, nonce?, name? }`); used by the iOS app. Also redeems optional web handoff codes (`{ handoffCode, nonce }`) |
| POST | `/api/auth/oauth/apple/callback` | Apple `form_post` callback for the optional web handoff flow; redirects to the app deep link with a single-use `code` |
| POST | `/api/auth/logout` | Logout |
| GET | `/api/auth/me` | Current customer from Bearer token |
| GET | `/api/profile` | Customer profile |
| GET | `/api/loyalty` | Loyalty points, tier, perks, point history |
| DELETE | `/api/account` | Delete customer account |

### catalog-service

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/services` | List salon services |
| GET | `/api/services/{id}` | Service detail |
| GET | `/api/catalog/categories` | List service categories |
| GET | `/api/catalog/services` | List catalog services |
| GET | `/api/catalog/services/{id}` | Catalog service detail |

### booking-service

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/bookings` | List customer bookings (`?start=YYYY-MM-DD&end=YYYY-MM-DD`) |
| GET | `/api/bookings/upcoming` | Upcoming bookings |
| POST | `/api/bookings` | Create a booking (snapshots customer + service data) |
| DELETE | `/api/bookings/{id}` | Cancel a booking |
| GET | `/api/treatments` | Completed treatments and invoices |

### testimonial-service

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/testimonials` | List testimonials |
| POST | `/api/testimonials` | Create a testimonial |

### staff-service (`/api/staff/*`)

All endpoints require a **staff** Bearer token unless noted otherwise. Customer tokens are rejected with `401`.

#### Auth & session

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/api/staff/auth/login` | Public | Email/password login (manager setup / admin) |
| POST | `/api/staff/login` | Device credentials in body | PIN unlock on an enrolled device |
| POST | `/api/staff/refresh` | Refresh token | Rotate refresh token and issue new access token |
| POST | `/api/staff/revoke` | Bearer or refresh token | Revoke current session (or `all: true` / `staffId`) |
| POST | `/api/staff/lock` | Bearer | Auto-lock: revoke session and clear device staff |
| GET | `/api/staff/me` | Bearer | Current staff, role, device and permissions |
| GET | `/api/staff/permissions` | Bearer | Role permission matrix |

#### Devices & staff accounts

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| POST | `/api/staff/devices/enroll` | OWNER, MANAGER | Create one-time enrollment token for a tablet |
| POST | `/api/staff/devices/activate` | Public with token | Exchange enrollment token for one-time `deviceSecret` |
| POST | `/api/staff/devices/{id}/staff` | Device secret | List active staff for the PIN picker |
| GET | `/api/staff/devices` | OWNER, MANAGER | List devices |
| POST | `/api/staff/devices/{id}/revoke` | OWNER, MANAGER | Revoke device and its sessions |
| GET | `/api/staff/accounts` | OWNER, MANAGER | List staff accounts |
| GET | `/api/staff/directory` | All (queue:read) | Active staff id/name/role for assignment pickers |
| POST | `/api/staff/accounts` | OWNER, MANAGER | Create staff account (only OWNER can create OWNER) |
| PATCH | `/api/staff/accounts/{id}` | OWNER, MANAGER | Update name/role/active |
| PUT | `/api/staff/accounts/{id}/pin` | OWNER/MANAGER or self + password | Set/reset PIN |
| DELETE | `/api/staff/accounts/{id}/pin` | OWNER/MANAGER or self | Revoke PIN |

#### Queue & workflow

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | `/api/staff/queue` | All (stylist read) | Day queue (`?date=YYYY-MM-DD`) with counts and balances |
| GET | `/api/staff/queue/{id}` | All | Booking detail with payments and discounts |
| PATCH | `/api/staff/queue/{id}/status` | Front desk/manager/owner; stylist assigned only | Advance staff workflow status |
| PATCH | `/api/staff/queue/{id}/assign` | OWNER, MANAGER, FRONT_DESK | Assign booking to a staff member |

#### Manual payments (v1: CASH / CARD / UPI)

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | `/api/staff/queue/{id}/payments` | All | List payments for a booking |
| POST | `/api/staff/queue/{id}/payments` | OWNER, MANAGER, FRONT_DESK | Record manual payment |
| POST | `/api/staff/queue/{id}/discounts` | OWNER, MANAGER | Apply discount (reason required) |
| GET | `/api/staff/payments/{id}/refunds` | All | List refunds for a payment |
| POST | `/api/staff/payments/{id}/refunds` | OWNER, MANAGER | Record manual refund (reason required) |

#### Audit & realtime

| Method | Path | Roles | Description |
|--------|------|-------|-------------|
| GET | `/api/staff/audit` | OWNER, MANAGER | Query audit log (`action`, `staffId`, `deviceId`, `entityType`, `entityId`, `from`, `to`, `limit`) |
| GET | `/api/staff/events` | Bearer or `?access_token=` | Server-Sent Events: `connected`, `queue.updated`, `payment.recorded`, `payment.refunded`, `device.enrolled`, `device.activated`, `device.revoked`, `device.locked` |

The full staff contract is at [`staff-service/openapi.yaml`](staff-service/openapi.yaml).

---

## Authentication & Token Model

- **Customer tokens** (auth-service): HS256 JWT signed with `JWT_SECRET`, claims include `sub`, `email`, `name`, `typ: "customer"`, 7-day expiry. Accepted by customer services; rejected by `/api/staff/*`.
- **Staff tokens** (staff-service): HS256 JWT signed with the same `JWT_SECRET` but with `iss: "brillo-api"`, `aud: "brillo-staff"`, `typ: "staff"`, `sid` (session id), `dev` (device id), and `role`. Access token TTL 15 minutes (`STAFF_ACCESS_TTL_SECONDS`), refresh token TTL 12 hours (`STAFF_REFRESH_TTL_SECONDS`), rotated on every refresh. Refresh-token replay revokes the session family (`TOKEN_REUSE`). Customer tokens are rejected on staff endpoints, and staff tokens are rejected on customer endpoints.
- **Device enrollment:** an OWNER/MANAGER enrolls a device (`POST /api/staff/devices/enroll`, returns one-time enrollment token valid 15 minutes), the tablet activates it (`POST /api/staff/devices/activate`, returns one-time `deviceSecret`), and stores the secret in Keychain (iPad) or Keystore-backed storage (Android). The secret is used for staff-list lookup and PIN login.
- **PIN lockout:** 5 failed PIN/password attempts lock the account for 5 minutes (`423 Locked` with `retryAfterSeconds` / `lockedUntil`). PINs and passwords are BCrypt-hashed.

### Social sign-in

- Client usage is platform-specific: **Brillo-Android** supports Google sign-in only, and **Brillo-iOS** supports Sign in with Apple only. The backend keeps both provider endpoints available for their respective apps.
- `POST /api/auth/oauth/{provider}` (`provider` = `google` or `apple`) accepts a JSON body and returns the same `{ token, user }` response as password login. Google accepts `{ idToken, nonce? }`; native Apple accepts `{ idToken, nonce?, name? }`, where the client sends the raw nonce (its SHA-256 hash is in the token's `nonce` claim) and optional display name.
- ID tokens are verified server-side against the provider JWKS (issuer, expiry, configured audiences, and nonce when supplied) before an account is linked or created.
- Accounts are linked by `(provider, subject)` in `oauth_accounts`, then by verified email to an existing customer. New accounts receive the 100-point welcome bonus. Account deletion also removes the customer's linked `oauth_accounts` rows.
- Optional Apple web handoff: the backend also supports a browser-based Apple flow (`response_type=code id_token`, `response_mode=form_post`) with a hashed nonce in the authorize URL and the raw nonce kept by the client. Apple posts the result to `POST /api/auth/oauth/apple/callback`; the backend stores the ID token in `oauth_handoffs` with a 5-minute TTL and redirects to `APPLE_APP_CALLBACK_URI?code=...&state=...`. The client redeems the code with `POST /api/auth/oauth/apple` (`{ handoffCode, nonce }`). Handoffs are consumed in their own transaction so a failed token verification cannot make a code reusable. The current Android and iOS apps use native platform flows and do not call this endpoint.

---

## Database Schema

### auth_db

```sql
users
├── id              TEXT (PK)
├── name            VARCHAR
├── email           VARCHAR (unique)
├── password_hash   VARCHAR
├── loyalty_points  INTEGER
├── referral_code   VARCHAR (unique)
└── created_at      TIMESTAMPTZ

perks, point_history

oauth_accounts
├── id              TEXT (PK)
├── user_id         TEXT (FK → users.id)
├── provider        VARCHAR      -- google / apple
├── subject         VARCHAR      -- provider-stable subject
├── email           VARCHAR
├── created_at      TIMESTAMPTZ
└── UNIQUE (provider, subject)

oauth_handoffs
├── code            VARCHAR (PK) -- single-use, 5-minute TTL
├── provider        VARCHAR
├── id_token        VARCHAR(4096)
├── name            VARCHAR
├── created_at      TIMESTAMPTZ
└── expires_at      TIMESTAMPTZ
```

### catalog_db

```sql
services
├── id             BIGINT (PK)
├── name           VARCHAR
├── description    TEXT
├── price          NUMERIC(10,2)
├── duration_minutes INTEGER
├── image_url      VARCHAR
└── category_id    BIGINT (FK → categories.id)

categories
```

### booking_db

Owned jointly by `booking-service` (Hibernate `ddl-auto=update`) and `staff-service` (Flyway, `ddl-auto=none`):

```sql
bookings
├── id                  VARCHAR (PK)
├── customer_id         VARCHAR
├── customer_name       VARCHAR      -- snapshot from customer JWT `name`
├── customer_email      VARCHAR      -- snapshot from customer JWT `email`
├── service_id          BIGINT
├── service_name        VARCHAR      -- snapshot from catalog
├── service_description VARCHAR
├── stylist_name        VARCHAR
├── price_amount        NUMERIC(10,2)
├── appointment_date    VARCHAR
├── appointment_time    VARCHAR
├── status              VARCHAR      -- customer-visible: UPCOMING / COMPLETED / CANCELLED
├── staff_status        VARCHAR      -- staff workflow status (see below)
├── assigned_staff_id   VARCHAR (FK → staff_accounts.id)
├── checked_in_at       TIMESTAMPTZ
├── started_at          TIMESTAMPTZ
├── completed_at        TIMESTAMPTZ
└── created_at          TIMESTAMPTZ

treatments, invoices, invoice_line_items

-- staff-service tables (Flyway V1__staff_schema.sql)
staff_accounts, devices, staff_pins, staff_sessions, audit_log,
payments, refunds, booking_discounts
```

Staff workflow statuses (`bookings.staff_status`): `REQUESTED`, `CONFIRMED`, `UPCOMING`, `CHECKED_IN`, `IN_SERVICE`, `COMPLETED`, `CANCELLED`, `NO_SHOW`.
Customer-visible `bookings.status` stays `UPCOMING` until the booking is `COMPLETED` (→ `COMPLETED`) or `CANCELLED`/`NO_SHOW` (→ `CANCELLED`).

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

## Running Locally

### Docker Compose (recommended)

```bash
cd Services
docker compose up --build
```

- Gateway: `http://localhost:3000`
- Postgres: `localhost:5433` (`brillo` / `brillo_dev_password`)
- `staff-service` runs Flyway `V1__staff_schema.sql` on `booking_db` at startup and seeds demo staff when `SEED_DEMO_DATA=true`.

### Individual services

Build with JDK 21 (Lombok 1.18.30 is incompatible with newer JDKs):

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
cd Services/<service>
mvn spring-boot:run
```

Local Postgres (for example the `brillo-db` container on port 5433) must have `auth_db`, `catalog_db`, `booking_db`, and `testimonial_db` created. Default connection settings are `DB_HOST=localhost`, `DB_PORT=5433`, `DB_USER=brillo`, `DB_PASSWORD=brillo_dev_password`.

### Social sign-in configuration

`auth-service` verifies provider ID tokens server-side with each provider's JWKS; no provider client secrets or private keys are stored in the repo. Configure real values via environment variables (Docker Compose `.env` or Kubernetes env overrides):

| Variable | Description |
|----------|-------------|
| `GOOGLE_OAUTH_CLIENT_IDS` | Comma-separated Google OAuth client IDs accepted as token audiences (the Android app's web client ID). |
| `APPLE_CLIENT_IDS` | Comma-separated Apple audiences accepted as token audiences (the iOS bundle ID, plus an optional web Service ID if using the web handoff flow). |
| `APPLE_APP_CALLBACK_URI` | Deep link that `/api/auth/oauth/apple/callback` redirects to after an optional Apple web handoff. Default: `com.naillounge.brillocolor://oauth/apple/callback`. |

If a provider's client IDs are empty, that provider's endpoint returns `503` with a "not configured yet" message while email/password authentication keeps working. Placeholder values are wired in `auth-service/src/main/resources/application.properties`, `docker-compose.yml`, and `k8s/auth-service.yaml`.

### Demo accounts

- Customer: `anna@example.com` / `demo1234`
- Staff: `admin@brillo.com` / `admin1234` (OWNER), `manager@brillo.com`, `frontdesk@brillo.com`, `stylist@brillo.com` / `brillo1234`
- Demo PIN for all seeded staff: `1234`

---

## Testing

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
cd Services/<service>
mvn test
```

- Each service has Spring Boot integration tests; the `test` profile uses H2 (`staff-service` disables Flyway and uses `ddl-auto=create-drop`).
- `staff-service` tests cover token isolation, device enrollment/PIN login/refresh rotation/reuse revocation, PIN lockout, RBAC, queue transitions/assignment, manual payments/discounts/refunds, audit, and SSE streaming.
- CI (`.github/workflows/ci-cd.yml`) runs tests, SonarQube analysis, image builds, and Kubernetes deploys for all six services.

---

## Kubernetes

Manifests live in [`k8s/`](k8s/) — see [`k8s/README.md`](k8s/README.md). Images are built per service from each service's `Dockerfile` and deployed alongside `postgres.yaml` and `ingress.yaml`. NGINX Ingress routes `/api` to `gateway-service`; `gateway-service` routes to the internal service DNS names.

---

## Known Gaps / Next Steps

- `staff-service` shares `booking_db` with `booking-service` in v1; split to `staff_db` once a cross-service sync mechanism exists.
- Payment provider integration is not included; v1 records CASH/CARD/UPI manually behind the `PaymentProvider` / `ManualPaymentProvider` abstraction.
- `clients`, notes/formulas, service requests, stations, cash shifts, dashboard, push tokens, and idempotency keys are planned for later phases.
- Production hardening: replace dev JWT secret, enable HTTPS, set up backups/PITR, and restrict CORS origins.
