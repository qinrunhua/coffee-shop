# Coffee Shop — Order & Checkout API

A production-minded backend vertical slice for a single coffee shop, built with
**Java 17 + Spring Boot 3**. It implements the "Order and Checkout" slice from
the senior backend assignment: server-authoritative pricing, a 1+1 combo offer,
atomic inventory deduction, idempotent order/payment, and an owner-only paid
queue.

## Deliverables

| Artifact | Location |
|---|---|
| Source code | `src/main/java` |
| OpenAPI contract used | `src/main/resources/static/openapi.yaml` |
| Database schema (DDL + seed) | `src/main/resources/schema.sql` |
| Design note | `DESIGN.md` |
| AI-assisted development disclosure | `AI_DISCLOSURE.md` |
| Tests | `src/test/java` |
| Setup / run instructions | this README + `run.bat` + `docker-compose.yml` |

## Scope

This slice intentionally delivers only the required API surface. It does **not**
include a customer/owner UI, menu CRUD, promotion admin, daily report, real
payment gateways, tax, multi-store, event bus, or microservices.

## Run it

### Docker (preferred) — MySQL + app

```bash
docker compose up --build
```

Spins up a **MySQL 8** database and the app together. The service listens on
`http://localhost:8080`; health check hits `GET /api/v1/menu`.

### Local dev — embedded H2 (no database install needed)

```bash
mvn spring-boot:run
```

Requires JDK 17. Uses a file-backed H2 database (`./data/coffeeshop`) so data
survives restarts; `ddl-auto: create` drops/recreates schema each start, and
`SeedData` re-inserts the reference catalogue.

### Production — MySQL profile (standalone)

With a MySQL instance already running (e.g. `localhost:3306/coffeeshop`):

```bash
SPRING_PROFILES_ACTIVE=mysql MYSQL_URL=jdbc:mysql://localhost:3306/coffeeshop MYSQL_USER=coffee MYSQL_PASSWORD=coffee mvn spring-boot:run
```

The `mysql` profile uses `ddl-auto: update` (no destructive schema reset) and
reads `MYSQL_URL` / `MYSQL_USER` / `MYSQL_PASSWORD` from the environment.

### Windows one-click script

A self-contained `run.bat` bundles the local JDK 17 / Maven environment so you
don't have to configure system `JAVA_HOME`:

```bat
run.bat            :: package (if needed) then start the service
run.bat test       :: mvn test
run.bat package    :: mvn -DskipTests package
run.bat clean      :: mvn clean
```

It expects the portable toolchain at `D:\jdk\extract\jdk-17.0.21.1+2` and
`D:\jdk\extract\apache-maven-3.9.9` (edit the two paths at the top of the script
if yours differ). The Maven local repository is pinned to `D:\jdk\.m2`.

## Demo credentials (local only)

- Owner (HTTP Basic): `owner` / `change-me`
- These are demo-only. A real deployment must read a hashed secret from the
  environment and serve traffic over TLS.

## Sample requests

```bash
# Menu
curl http://localhost:8080/api/v1/menu

# Create order (2 cappuccinos + 1 croissant)
curl -i -X POST http://localhost:8080/api/v1/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-key-1' \
  -d '{"customerName":"Alex","items":[{"itemId":"cappuccino","quantity":2},{"itemId":"croissant","quantity":1}]}'

# Get order (use returned id)
curl http://localhost:8080/api/v1/orders/<ORDER_ID>

# Simulate payment (APPROVE or DECLINE)
curl -X POST http://localhost:8080/api/v1/orders/<ORDER_ID>/payments/mock \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-key-pay-1' \
  -d '{"outcome":"APPROVE"}'

# Receipt (only after PAID)
curl http://localhost:8080/api/v1/orders/<ORDER_ID>/receipt

# Owner paid queue
curl -u owner:change-me http://localhost:8080/api/v1/owner/orders
```

## API contract

`src/main/resources/static/openapi.yaml` is the OpenAPI 3.0 contract this
service implements (identical to the supplied `openapi-draft.yaml`, with no
incompatible changes).

## Design choices

- **Transaction boundary** — order creation and payment each run in a single
  `@Transactional` unit. Payment deducts stock for every line and flips status
  atomically; any failure (e.g. insufficient stock) rolls the whole unit back.
- **Price snapshot** — `OrderLine` stores `unitPriceMinor`/`lineTotalMinor` at
  creation; later catalogue changes never affect an existing order.
- **Inventory race safety** — deduction uses a conditional update
  (`UPDATE ... SET stock = stock - :q WHERE stock >= :q`), so concurrent
  purchasers cannot drive stock negative. The last-item contest lets at most one
  winner through; the loser gets `409 INSUFFICIENT_STOCK`.
- **Persistence** — Spring Data JPA over an embedded transactional H2 database
  (file-backed). Swappable for PostgreSQL via a driver change.
- **Idempotency-key lifecycle** — a unique `idempotency_key` column plus a
  SHA-256 payload fingerprint. Same key + same payload replays the original
  order; same key + different payload returns `409 IDEMPOTENCY_KEY_REUSED`. The
  unique constraint also closes the concurrent-create race (the loser's insert
  fails and recovers the winner). Payment idempotency is structural: re-approving
  a `PAID` order is a no-op, and declines never touch stock.
- **Money** — all amounts are integer minor units (cents); no floating point.
- **Security** — owner endpoint requires HTTP Basic; the demo credential is
  BCrypt-hashed in memory, never logged or stored in plaintext.

## Tests

`mvn test` runs the integration suite covering the eight minimum cases: pricing
example (1150), invalid quantity, unknown item, duplicate create, conflicting
payload reuse, declined payment, successful payment + retry, insufficient stock,
and owner auth + deterministic queue ordering.

An additional `ConcurrencyRaceTest` exercises the last-item inventory contest:
eight threads race to buy a stock-of-1 item and assert exactly one winner with
stock landing on zero (never negative).

### Verified on this machine (Windows)

| Check | Result |
|---|---|
| `mvn test` | **10 tests, 0 failures, 0 errors — BUILD SUCCESS** |
| `mvn -DskipTests package` | produces `target/coffee-shop-1.0.0.jar` (~50 MB) |
| Smoke run (`java -jar`) | GET /menu returns seeded catalogue; POST /orders returns `subtotal 1250 − discount 100 = total 1150`; APPROVE payment flips status to `PAID`; receipt works; owner queue returns `401` unauthenticated / `200` with `owner:change-me` |

## Assumptions & limitations

- Single currency (`USD`), single shop; demo owner credentials and H2 are
  local-demo shortcuts, flagged as such above.
- Order numbers use an in-memory sequential counter (`C-1001...`); a multi-node
  deployment needs a DB sequence or snowflake id.
- Payment is deterministic/simulated per the assessment; no real gateway or
  asynchronous provider callbacks are wired in.
