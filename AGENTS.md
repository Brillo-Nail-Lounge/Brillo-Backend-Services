# AGENTS.md — Brillo Backend Services

Java 21 / Spring Boot 3.2.1 Maven microservices behind Spring Cloud Gateway. Repo: `git@github.com:Brillo-Nail-Lounge/Brillo-Backend-Services.git` (current branch `feat/social-login`; uncommitted catalog-admin work). Related docs: `README.md`, `staff-service/openapi.yaml`, `k8s/README.md`, workspace `../AGENTS.md`.

## Modules

| Directory | Port | Database | Purpose |
|---|---|---|---|
| `gateway-service/` | 3000 | — | Spring Cloud Gateway, CORS (all origins in dev), routes below |
| `auth-service/` | 8081 | `auth_db` | Customer register/login, Google + Apple OAuth, profile, loyalty, account deletion, demo seed |
| `catalog-service/` | 8082 | `catalog_db` | Customer catalog + owner catalog admin (`/api/catalog/admin/**`), DB-backed offers/studio |
| `booking-service/` | 8083 | `booking_db` | Customer bookings + treatments/invoices; Hibernate `ddl-auto=update` |
| `testimonial-service/` | 8084 | `testimonial_db` | Testimonials |
| `staff-service/` | 8085 | `booking_db` (shared) | Staff auth/devices/PIN, queue/workflow, payments/discounts/refunds, audit, SSE; Flyway owns schema |

Gateway routes (`gateway-service/src/main/resources/application.yml`):

- `/api/auth/**`, `/api/profile`, `/api/loyalty`, `/api/account` → auth-service
- `/api/services/**`, `/api/catalog/**` → catalog-service (includes `/api/catalog/admin/**`)
- `/api/bookings/**`, `/api/treatments/**` → booking-service
- `/api/testimonials/**` → testimonial-service
- `/api/staff/**` → staff-service

## Build & Run

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # required; Lombok 1.18.30 breaks newer JDKs
cd Services
docker compose up --build                          # Postgres 5433 + all six services
# or an individual service:
cd Services/<service>
mvn -DskipTests package
mvn spring-boot:run
```

- Local Postgres defaults: `localhost:5433`, `brillo` / `brillo_dev_password`; databases `auth_db`, `catalog_db`, `booking_db`, `testimonial_db`.
- Existing tests (Spring Boot integration tests, H2 test profile) live under each service's `src/test`; **do not run or edit tests unless the user explicitly asks**.
- Each service exposes `/actuator/health`; gateway `http://localhost:3000`.

## Auth & Permissions

- **Customer tokens (auth-service):** HS256 JWT (`JWT_SECRET`), claims `sub`, `email`, `name`, `typ: "customer"`, 7-day expiry. Rejected by `/api/staff/*`.
- **Staff tokens (staff-service):** HS256 with `iss: "brillo-api"`, `aud: "brillo-staff"`, `typ: "staff"`, `sid` (session), `dev` (device), `role`. Access TTL 15 min (`STAFF_ACCESS_TTL_SECONDS=900`), refresh TTL 12 h (`STAFF_REFRESH_TTL_SECONDS=43200`), rotating; replay revokes the session family (`TOKEN_REUSE`). Customer tokens rejected on staff endpoints; staff tokens rejected on customer endpoints.
- **Device enrollment:** OWNER/MANAGER calls `POST /api/staff/devices/enroll` (15-min one-time token) → tablet calls `POST /api/staff/devices/activate` (returns one-time `deviceSecret`, stored in Keychain/Keystore) → `POST /api/staff/devices/{id}/staff` lists active staff → `POST /api/staff/login` with `{ deviceId, deviceSecret, staffId, pin }`.
- **Lockout:** 5 failed PIN/password attempts lock the account for 5 minutes (`423` with `retryAfterSeconds` / `lockedUntil`); BCrypt hashes.
- **Roles:** `OWNER`, `MANAGER`, `FRONT_DESK`, `STYLIST`; enforce with `@RequirePermission(Permissions.X)`; matrix in `staff-service/security/Permissions.java`.
- **Permissions:** `queue:read`, `queue:write`, `queue:assign`, `payment:record`, `discount:apply`, `refund:create`, `device:manage`, `staff:manage`, `audit:read`, `catalog:manage`.
  - OWNER has all including `catalog:manage`.
  - MANAGER has all except `catalog:manage`.
  - FRONT_DESK: queue read/write/assign + payment:record.
  - STYLIST: queue:read and queue:write (assigned-booking restrictions enforced in `QueueService`).
- **OAuth split:** backend keeps both `POST /api/auth/oauth/google` and `POST /api/auth/oauth/apple`; customer iOS uses Apple only, customer Android uses Google only. Configure `GOOGLE_OAUTH_CLIENT_IDS`, `APPLE_CLIENT_IDS`, `APPLE_APP_CALLBACK_URI` via env (no provider secrets in repo). Empty IDs → provider returns `503` while email/password still works.

## Catalog Admin (OWNER only)

Implemented in `catalog-service`, behind gateway `/api/catalog/**`:

- Controller: `controller/AdminCatalogController.java` at `/api/catalog/admin`.
- Security: `security/AdminAuthInterceptor.java`, `security/StaffAuthorizationClient.java`, `security/AdminActor.java`, registered via `config/WebConfig.java`. Each request introspects the bearer token live against `${STAFF_SERVICE_URL}/api/staff/me` (`brillo.staff.base-url` in `application.properties`; default `http://localhost:8085`) and requires permission `catalog:manage` (OWNER only; MANAGER/others get `403`, invalid token `401`).
- Service/errors: `service/AdminCatalogService.java`, `exception/AdminApiException.java`, `exception/AdminExceptionHandler.java`.
- Entities/repos: `CatalogOffer` (`catalog_offers`), `StudioProfile` (`studio_profile`), `CatalogMeta` (`catalog_meta`), extended `ServiceItem` (`variantOrder`), plus repositories `CatalogOfferRepository`, `StudioProfileRepository`, `CatalogMetaRepository`.
- Seeding: `config/DataSeeder.java` is non-destructive (checks `catalog_meta` marker) and loads Luxe Prism Studio brochure content; authoritative source `/Users/anumriti/Downloads/LPS Brochure.pdf`. Current seeded catalog: 5 categories, 34 services, 21 add-ons, 3 offers, studio `Luxe Prism Studio`.
- Customer reads: `CatalogViewService` filters unavailable services/add-ons and paused offers and orders variants; customer DTO contracts (`OfferDto(badge,title,description)`, `StudioDto`, service/add-on/category DTOs) stay unchanged.
- Audit: every catalog mutation calls `POST /api/staff/audit` in `staff-service` (best-effort; failure logged, mutation still succeeds). `AuditController` POST is guarded by `@RequirePermission(Permissions.CATALOG_MANAGE)`, DTO `AuditWriteRequest`.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/catalog/admin/catalog` | Full snapshot: categories, services with variants, add-ons, offers, studio |
| POST | `/api/catalog/admin/services` | Create service group with ordered variants/options |
| PUT | `/api/catalog/admin/services/{groupKey}` | Replace service group, variants, prices |
| PATCH | `/api/catalog/admin/services/{groupKey}/availability` | Show/hide service group |
| DELETE | `/api/catalog/admin/services/{groupKey}` | Delete service group and variants |
| POST | `/api/catalog/admin/add-ons` | Create add-on |
| PUT | `/api/catalog/admin/add-ons/{id}` | Update add-on |
| DELETE | `/api/catalog/admin/add-ons/{id}` | Delete add-on |
| POST | `/api/catalog/admin/categories` | Create category (derives immutable `key`) |
| PUT | `/api/catalog/admin/categories/{categoryKey}` | Update category |
| DELETE | `/api/catalog/admin/categories/{categoryKey}` | Delete empty category |
| POST | `/api/catalog/admin/offers` | Create offer |
| PUT | `/api/catalog/admin/offers/{id}` | Update offer |
| DELETE | `/api/catalog/admin/offers/{id}` | Delete offer |
| PUT | `/api/catalog/admin/studio` | Update studio profile |

Service-group variants share `groupKey` and order via `variantOrder`. Categories with services cannot be deleted.

## Staff Service

- Canonical contract: `staff-service/openapi.yaml` (hand-written clients in iOS/Android validate against it).
- Flyway: `src/main/resources/db/migration/V1__staff_schema.sql` creates `staff_accounts`, `devices`, `staff_pins`, `staff_sessions`, `audit_log`, `payments`, `refunds`, `booking_discounts` and idempotently alters shared `bookings` (`staff_status`, `assigned_staff_id`, timestamps, snapshots, indexes/FKs/checks). `spring.flyway.enabled=true`, `ddl-auto=none`. Future migrations: `V2__*.sql`, etc.
- Shared `booking_db` with `booking-service` (Hibernate `ddl-auto=update`). Preserve customer `bookings.status` (`UPCOMING`/`COMPLETED`/`CANCELLED`); map staff workflow via `staff_status`:
  - `REQUESTED`, `CONFIRMED`, `UPCOMING`, `CHECKED_IN`, `IN_SERVICE` → customer `UPCOMING`
  - `COMPLETED` → `COMPLETED`; `CANCELLED`/`NO_SHOW` → `CANCELLED`
- Transitions (`QueueService.STATUS_TRANSITIONS`): `REQUESTED → CONFIRMED|CANCELLED|NO_SHOW`; `CONFIRMED → CHECKED_IN|CANCELLED|NO_SHOW`; `UPCOMING → CONFIRMED|CHECKED_IN|CANCELLED|NO_SHOW`; `CHECKED_IN → IN_SERVICE|CANCELLED|NO_SHOW`; `IN_SERVICE → COMPLETED`; terminal `COMPLETED|CANCELLED|NO_SHOW`. Stylists only mutate assigned bookings and only `CHECKED_IN → IN_SERVICE → COMPLETED`. Invalid transition `409`.
- Manual payments only (`CASH`/`CARD`/`UPI`, optional reference) behind `PaymentProvider` + `ManualPaymentProvider`; overpayment `409` with `balance`; refunds cannot exceed unrefunded amount (`400` with `refundable`); discounts/refunds require reason and OWNER/MANAGER.
- SSE `GET /api/staff/events` (`text/event-stream`; `Authorization: Bearer` or `?access_token=`): `connected`, `queue.updated`, `payment.recorded`, `payment.refunded`, `device.enrolled`, `device.activated`, `device.revoked`, `device.locked`; heartbeat `:ping` every 25 s; clients refetch snapshots on reconnect.
- Demo seed: `DemoDataSeeder` runs when `brillo.demo-data.enabled` (`SEED_DEMO_DATA`, default true) on empty DB.
- Key packages: `controller`, `service`, `repository`, `entity`, `dto`, `security` (`Permissions`, `RequirePermission`, interceptors, JWT), `config`, `exception`, `payment`, `util`.

## Configuration / Env Vars

- DB: `DB_HOST` (localhost), `DB_PORT` (5433 local; 5432 in compose/k8s), `DB_NAME`, `DB_USER` (`brillo`), `DB_PASSWORD` (`brillo_dev_password`).
- JWT: `JWT_SECRET` (local default `brillo-local-dev-jwt-secret-change-me`; replace in production).
- Staff: `STAFF_ACCESS_TTL_SECONDS` (900), `STAFF_REFRESH_TTL_SECONDS` (43200), `DEVICE_ENROLLMENT_TTL_SECONDS` (900), `SEED_DEMO_DATA` (true).
- Catalog admin: `STAFF_SERVICE_URL` (catalog-service `brillo.staff.base-url`, default `http://localhost:8085`; wired in `docker-compose.yml` and `k8s/catalog-service.yaml`).
- OAuth: `GOOGLE_OAUTH_CLIENT_IDS`, `APPLE_CLIENT_IDS`, `APPLE_APP_CALLBACK_URI`.
- Gateway: `AUTH_SERVICE_URL`, `CATALOG_SERVICE_URL`, `BOOKING_SERVICE_URL`, `TESTIMONIAL_SERVICE_URL`, `STAFF_SERVICE_URL`.

## Database Summary

- `auth_db`: `users`, `perks`, `point_history`, `oauth_accounts` (`(provider, subject)` unique), `oauth_handoffs` (single-use 5-min TTL).
- `catalog_db`: `categories`, `services` (now with `variant_order`), `catalog_offers`, `studio_profile`, `catalog_meta`. Hibernate `ddl-auto=update` adds new tables/columns.
- `booking_db`: shared; `booking-service` owns `bookings`, `treatments`, `invoices`, `invoice_line_items`; `staff-service` owns `staff_accounts`, `devices`, `staff_pins`, `staff_sessions`, `audit_log`, `payments`, `refunds`, `booking_discounts` and alters `bookings` via Flyway.
- `testimonial_db`: `testimonials`.
- `staff_db` in `init.sql` is reserved for a future split; unused in v1.

## Gotchas

- JDK 21 only; see `export JAVA_HOME` above.
- Do not change customer-facing catalog responses while working on admin catalog; admin DTOs live in `dto/AdminCatalogDtos.java`.
- Catalog admin auth is live introspection (not local JWT parsing) — `staff-service` must be reachable via `STAFF_SERVICE_URL` for admin endpoints to work.
- Hibernate `ddl-auto=update` on catalog-service means new entities auto-create tables; no Flyway there.
- `staff-service` test profile disables Flyway and uses H2 `create-drop`; do not rely on Flyway behavior in tests.
- Never enable `SEED_DEMO_DATA` in production; demo credentials are dev only.
- Don't put real provider secrets/keys in `application.properties`, compose or k8s manifests.
- Customer iOS = Apple only, customer Android = Google only — don't re-add the other provider to either client.

## Current Uncommitted Work (`feat/social-login`)

Catalog admin implementation and related updates are uncommitted: modified `catalog-service` (`DataSeeder`, `ServiceItem`, `CategoryRepository`, `ServiceItemRepository`, `CatalogViewService`, `application.properties`), `docker-compose.yml`, `k8s/catalog-service.yaml`, `staff-service/openapi.yaml`, `AuditController`, `Permissions`; new `WebConfig`, `AdminCatalogController`, `AdminCatalogDtos`, catalog entities/repos/security/exception/service, `AuditWriteRequest`. Build is green with `mvn` (backend was compiled and run locally).
