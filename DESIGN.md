# Design Note — Order & Checkout API

This is the short design note required by the assignment. It explains the four
design decisions the reviewer is most likely to probe: **transaction boundary**,
**price snapshot**, **persistence**, and **idempotency-key lifecycle**.

---

## 1. Transaction boundary

Both order creation and payment are a **single `@Transactional` unit**:

- **Create order** — validate idempotency, compute the price snapshot, build the
  `Order` and its `OrderLine`s, then persist the order *and* its idempotency
  record together. If any step fails, nothing is persisted.
- **Payment (APPROVE)** — for every line, run the atomic conditional stock
  decrement, then flip the order to `PAID`. If *any* line hits insufficient
  stock, the whole transaction rolls back, so a partial deduction can never
  happen (no line is left half-deducted, no order is left half-paid).

Read-only paths (`getOrder`, `getReceipt`, `getPaidOrders`, menu) run in
`readOnly` transactions.

**Why the DTO mapping happens inside the service layer** — `open-in-view` is
disabled (see §3), so the lazy `Order.lines` collection must be touched while
the session is still open. `OrderService.initialize(...)` force-loads the
collection inside the transaction so controller-layer DTO mapping never throws a
`LazyInitializationException`.

## 2. Price snapshot

Every `OrderLine` stores `unitPriceMinor` and `lineTotalMinor` at creation time.
The order's `subtotalMinor`, `discountMinor` and `totalMinor` are computed once,
server-side, and persisted. Later catalogue or promotion changes **never** change
an existing order — a paid order's receipt is always reproducible from its
snapshot.

All amounts are **integer minor units (cents)**. Floating-point money is
prohibited by the spec, and the code never uses `double`/`BigDecimal` for money.

### The 1+1 combo discount

For an offer pairing items A and B at bundle price `P`:

```
pairs        = min(quantity(A), quantity(B))
saving       = (price(A) + price(B)) - P
discount     = saving * pairs        (only if saving > 0)
```

After each offer, the paired quantities are subtracted so **each item unit can be
discounted at most once**. The seed catalogue has no overlapping offers, so a
single pass is correct.

## 3. Persistence

- **Store**: Spring Data JPA over an embedded, transactional database. Three
  runtime targets are supported and interchangeable via Spring profiles:
  - **Local dev / CI**: embedded **H2** (file-backed at `./data/coffeeshop`,
    PostgreSQL-compatible mode).
  - **Test**: in-memory H2 (`jdbc:h2:mem:`), isolated per run.
  - **Production**: **MySQL 8** (activated with `--spring.profiles.active=mysql`,
    `ddl-auto: update`), reading `MYSQL_URL` / `MYSQL_USER` / `MYSQL_PASSWORD`
    from the environment. See `application-mysql.yml`.
- **Schema**: six tables — `category`, `menu_item`, `combo_offer`, `orders`,
  `order_line`, `idempotency_record`. The MySQL reference DDL is in
  `src/main/resources/schema.sql`; on H2 the same entities are created
  automatically by Hibernate (`ddl-auto: create`).
- **Schema strategy**: local H2 demo uses `ddl-auto: create` (drops/recreates on
  startup; `SeedData` re-inserts the catalogue). Production MySQL uses
  `ddl-auto: update` so restarts never wipe data. A production build would
  switch to a real migration tool (Flyway/Liquibase) instead of `update`.
- **Concurrency**: the inventory deduction is a **conditional UPDATE** —

  ```sql
  UPDATE menu_item
     SET available_stock = available_stock - :q
   WHERE item_id = :itemId AND available_stock >= :q
  ```

  The database evaluates `available_stock >= :q` atomically within the single
  statement. A row count of `0` means "not enough stock", which the service maps
  to `409 INSUFFICIENT_STOCK` and rolls back. Because the guard lives in the
  `WHERE` clause, concurrent buyers cannot drive stock negative — no explicit
  row lock or `SELECT ... FOR UPDATE` is needed, and the approach is portable
  across engines. This is proven directly by `ConcurrencyRaceTest`.

## 4. Idempotency-key lifecycle

Every create/pay request carries an `Idempotency-Key` header. A
`idempotency_record` row stores the key, a **SHA-256 fingerprint of the canonical
request body**, and a reference to the created order.

| Retry scenario | Behaviour |
|---|---|
| Same key + same payload | Replay the original order (no duplicate) |
| Same key + different payload | `409 IDEMPOTENCY_KEY_REUSED` |
| Concurrent same key | Unique constraint on `idempotency_key` makes one insert win; the loser's insert fails and recovers the winner's order |

The fingerprint is **canonical** (items sorted by `itemId`) so that reordering
lines does not count as a different payload. Payment idempotency is structural:
re-approving a `PAID` order is a no-op, and a `DECLINE` never touches stock, so
payment retries are harmless even with *different* keys.

---

## Error mapping (summary)

| Condition | HTTP | Code |
|---|---|---|
| Validation failure (bad name/quantity) | 400 | `VALIDATION_FAILED` |
| Unknown / unavailable item | 422 | `ITEM_NOT_FOUND` |
| Order not found | 404 | `ORDER_NOT_FOUND` |
| Insufficient stock | 409 | `INSUFFICIENT_STOCK` |
| Idempotency key reused with different payload | 409 | `IDEMPOTENCY_KEY_REUSED` |
| Receipt before payment | 409 | `ORDER_NOT_PAID` |
| Owner endpoint unauthenticated | 401 | `UNAUTHORIZED` |

Errors are shaped by `ApiError { code, message, details? }` via
`GlobalExceptionHandler`, so clients get stable machine-readable codes.
