# StockFlow — Spring Boot 4.2 (`upgrade/4.0-to-4.2`)

Warehouse inventory and order fulfillment sample, used as an upgrade case study: 2.7 → 3.5 → 4.0 → 4.2.
This branch is the **4.0 → 4.2 step**, built on tag `v4.0` (Spring Boot 4.0's open source support ends on
2026-12-31). Every change made here is explained in [`docs/upgrade-4.2.md`](docs/upgrade-4.2.md); the earlier
steps are in [`docs/upgrade-4.0.md`](docs/upgrade-4.0.md) (3.5 → 4.0) and [`docs/upgrade-3.5.md`](docs/upgrade-3.5.md)
(2.7 → 3.5). See [Upgrade status](#upgrade-status).

Stack: Spring Boot 4.2.0, Java 17, Tomcat, Spring Data JPA (Hibernate 7.4) + PostgreSQL + Flyway 12,
Spring Kafka 4.2, Spring Batch 6.1, Spring Security 7.2 (SecurityFilterChain), Jackson 3, RestClient + Apache
HttpClient 5, MapStruct + Lombok, springdoc-openapi 3.2, Actuator + Prometheus.

## How to run

Prerequisites: JDK 17+ (built with `--release 17`), Maven 3.8+, Docker.

A database created by the 2.7 or 3.5 version can be reused: Flyway `V3` and `V4` upgrade the Spring Batch
metadata tables (Batch 4 → 5 → 6).

```bash
docker compose up -d          # postgres:15 on 5432 and Kafka (KRaft) on 9092
mvn spring-boot:run           # app on http://localhost:8080
```

- Swagger UI: http://localhost:8080/swagger-ui.html (public)
- Health: http://localhost:8080/actuator/health (public)
- Prometheus: http://localhost:8080/actuator/prometheus (authenticated)

Users (HTTP Basic): `user/user` (USER) and `admin/admin` (USER, ADMIN).

Flyway creates the schema and seeds 3 warehouses (HAN, SGN, DAD), 20 products (`SKU-001` … `SKU-020`),
stock items (9 of them at or below their reorder level) and 2 suppliers.

### Tests

```bash
mvn verify     # unit tests (surefire) + *IT integration tests with Testcontainers (failsafe); Docker must be running
```

## Sample curl calls

```bash
# Products (USER can read, ADMIN can write)
curl -u user:user "http://localhost:8080/api/products?page=0&size=5&name=product%201"
curl -u user:user  http://localhost:8080/api/products/4
curl -u admin:admin -H 'Content-Type: application/json' -X POST http://localhost:8080/api/products \
  -d '{"sku":"SKU-100","name":"Desk lamp","price":{"amount":"19.90","currency":"USD"},"attributes":{"colour":"white"}}'

# Stock
curl -u user:user http://localhost:8080/api/warehouses/HAN/stock
curl -u admin:admin -H 'Content-Type: application/json' -X POST http://localhost:8080/api/stock/adjust \
  -d '{"sku":"SKU-002","warehouseCode":"HAN","delta":-5,"reason":"damaged"}'

# Sales order: create -> confirm (reserves stock, 409 if not enough) -> cancel (releases stock)
curl -u user:user -H 'Content-Type: application/json' -X POST http://localhost:8080/api/sales-orders \
  -d '{"customerName":"Ann","warehouseCode":"HAN","lines":[{"sku":"SKU-003","quantity":2}]}'
curl -u user:user -X POST http://localhost:8080/api/sales-orders/{id}/confirm
curl -u user:user -X POST http://localhost:8080/api/sales-orders/{id}/cancel
curl -u user:user http://localhost:8080/api/sales-orders/{id}

# Purchase order: create -> receive (stock in)
curl -u admin:admin -H 'Content-Type: application/json' -X POST http://localhost:8080/api/purchase-orders \
  -d '{"supplierId":{supplierId},"warehouseCode":"DAD","lines":[{"sku":"SKU-005","quantity":40,"unitPrice":{"amount":"3.20","currency":"USD"}}]}'
curl -u admin:admin -X POST http://localhost:8080/api/purchase-orders/{id}/receive

# Low-stock report (also runs every night at 02:00); writes reports/low-stock-<date>.csv
curl -u admin:admin -X POST "http://localhost:8080/api/admin/jobs/low-stock?date=2026-11-30"
```

Errors use one shape: `{"timestamp","status","code","message","path"}` — 400 validation, 404 not found,
409 insufficient stock / invalid status / report already generated for that date.

## How it fits together

- Every stock change goes through `StockService`, which always writes a `StockMovement` row
  (`AuditLogger`, created by the `AuditAutoConfiguration` registered in `AutoConfiguration.imports`, logs each one).
- Every sales-order status change publishes an `OrderEvent` to `stockflow.order-events` after the transaction
  commits. `OrderEventListener` consumes it and, for `CONFIRMED` events, writes an audit `StockMovement` with
  reference `EVT-SO-<id>-CONFIRMED` (idempotent on redelivery).
- `lowStockReportJob` (Spring Batch) reads stock items with `quantity <= reorderLevel` through a
  `JpaPagingItemReader` and writes a CSV.
- `SupplierClient` fetches `GET {app.supplier.base-url}/prices/{sku}` with `RestClient`.
- Every response carries an `X-Request-Id` header; the same id appears in log lines (MDC).

## Upgrade status

The 2.7 baseline (tag `v2.7-baseline`) deliberately used APIs that break during the upgrade; the list is
section 9 (“Intentional upgrade traps”) of [`stockflow-spring-boot-2.7-spec.md`](stockflow-spring-boot-2.7-spec.md).

On this branch:
- **Fixed for 3.5** (`upgrade/3.5`): traps #1–#12 and #16, plus six extra traps found on the way (exception
  handler signatures, `@WebMvcTest` security slice, Flyway database module, Spring Batch metadata in existing
  databases, springdoc, Testcontainers).
- **Fixed for 4.0** (tag `v4.0`): the remaining traps, `ant_path_matcher` (#13), Undertow (#14), Jackson 2
  serializers (#15) and the classic starters (#17), plus seven extra problems: Spring Batch 6 API,
  ExecutionContext format, Spring Batch 6 metadata in existing databases, Jackson 3 property order, Spring Kafka 4
  serializers, test slices / Testcontainers 2, and springdoc 3.
- **Fixed for 4.2** (tag `v4.2-from-4.0`): the APIs deprecated for removal in 4.2, `KafkaProperties.build*Properties()`
  → `KafkaConfigBuilder`, `RestTemplate` → `RestClient`, `TestRestTemplate` → `RestTestClient`, and `@Valid` on
  order-line lists (Hibernate Validator 9.1).

Each fix is one commit. [`docs/upgrade-3.5.md`](docs/upgrade-3.5.md), [`docs/upgrade-4.0.md`](docs/upgrade-4.0.md)
and [`docs/upgrade-4.2.md`](docs/upgrade-4.2.md) record the symptom, cause and fix of every trap (the 3.5 write-up
also compares OpenRewrite's `UpgradeSpringBoot_3_5` recipe).

## Choosing the upgrade path: one jump or minor by minor?

Rule of thumb: **cross the major version as its own step, then decide how to cover the minors.** Stepping
through the minors does not mean a release per version. It means checkpoints on one branch, each with a green
`mvn verify`, so every failure is tied to one version's release notes.

### 3.5 → 4.2

Go **3.5 → 4.0 → 4.1 → 4.2**:

1. **Latest 3.5.x first**, with zero deprecation warnings (`-Dmaven.compiler.showDeprecation=true`).
2. **3.5 → 4.0 as its own step.** This is where almost all the risk is: Spring Framework 7, Jakarta EE 11,
   Jackson 3, modular starters (see [`docs/upgrade-4.0.md`](docs/upgrade-4.0.md)).
3. **4.0 → 4.1 → 4.2.** Minor releases are much smaller, but Boot usually removes an API one or two minors after
   deprecating it. Jumping straight to 4.2 turns those deprecation warnings (which name the replacement) into
   bare compile errors. Building on 4.1 for a moment shows the warnings first.
4. **`spring-boot-properties-migrator`** at every step; remove it at the end.

A small project with good tests can merge 4.0 → 4.2 into one step, but should still keep 3.5 → 4.0 separate.

This branch merged 4.0 → 4.2 into one step: 4.0 had no deprecation warnings, and the bump to 4.2 compiled and
passed `mvn verify` before any change, so no removed API was in use and a 4.1 checkpoint would only have shown
the same warnings earlier. [`docs/upgrade-4.2.md`](docs/upgrade-4.2.md) has the details.

### 2.7 → 3.5

This case study did **2.7 → 3.5 in one jump** (see [`docs/upgrade-3.5.md`](docs/upgrade-3.5.md)), and that is
a reasonable default here, for a different reason than above:

- The cost of 2.7 → 3.0 (Java 17, `javax` → `jakarta`, Hibernate 6, Security 6, Batch 5) cannot be split.
  Intermediate 3.x versions add no safety to that part.
- Code written for 2.7 cannot use APIs that appeared in 3.0–3.4 and were removed later, so the "lost
  deprecation warnings" problem is mostly limited to Spring 5.x / Boot 2.x APIs, and Boot 3.0 already removed
  everything deprecated in 2.x.
- 3.0–3.4 are out of open source support, so they could only ever be checkpoints, never deploy targets.

It worked because of the preparation: **Java 17 first while still on 2.7**, a clean 2.7.18 with no deprecation
warnings, one commit per failure, and testing the real app against a 2.7 database.

The price was that problems from later 3.x minors arrived mixed in with the Jakarta errors, e.g. the
`flyway-database-postgresql` module (Flyway 10+, Boot 3.3), `@MockBean` deprecation (3.4), Spring Batch
metadata changes and springdoc 2. Each had to be traced back to its version by hand.

**Go 2.7 → 3.0 → (3.2) → 3.5 instead** when the project is large, has many third-party libraries or in-house
starters, uses Spring Cloud (each Boot version needs its own release train), or has weak tests. Then the
Jakarta migration is debugged alone on 3.0, and the later minors are smaller, separate steps.

## Appendix: if you are on Spring Boot 2.1

This case study starts at 2.7 because that is the required entry point for 3.x: the Spring team expects you
to be on the latest 2.7.x before moving to 3.0, and on the latest 3.5.x before moving to 4.x. A project still
on 2.1 therefore has one extra leg:

**2.1 → 2.7 → 3.5 → 4.2**

Avoid doing 2.1 → 2.7 in one jump as well. Within 2.x, deprecated APIs are usually removed one or two minor
releases later, so a big jump turns helpful deprecation warnings into bare compile errors, the same problem
as jumping straight from 2.7 to 4.2.

### What usually breaks on the way from 2.1 to 2.7

| Version | Typical breakage |
|---|---|
| 2.2 | `spring-boot-starter-test` switches to JUnit 5 (JUnit 4 still runs through the vintage engine) |
| 2.3 | Web starters no longer include validation: add `spring-boot-starter-validation`. Error responses no longer include `message` by default |
| 2.4 | New config file processing: `spring.profiles` in multi-document YAML becomes `spring.config.activate.on-profile`. The vintage engine is removed from `starter-test`, so JUnit 4 tests silently stop running. Versions lose the `.RELEASE` suffix |
| 2.5 | `spring.datasource.initialization-mode` becomes `spring.sql.init.*`. `data.sql` now runs before Hibernate (set `spring.jpa.defer-datasource-initialization`). `spring.batch.initialize-schema` becomes `spring.batch.jdbc.initialize-schema` |
| 2.6 | Circular bean references are prohibited by default. Spring MVC switches to `PathPatternParser` (the reason the baseline set `ant_path_matcher`, trap #13, removed on 4.0) |
| 2.7 | `AutoConfiguration.imports` and `@AutoConfiguration` are introduced. Spring Security 5.7 deprecates `WebSecurityConfigurerAdapter`. Flyway 8, H2 2.x |

### Suggested path

1. **2.1 → 2.3 → 2.5 → 2.7.** At each step add `spring-boot-properties-migrator`, run the tests and clear the
   deprecation warnings. On a large codebase, go one minor version at a time. OpenRewrite has a recipe per
   version (`org.openrewrite.java.spring.boot2.UpgradeSpringBoot_2_x`).
2. **On 2.7, move the JDK to 17 first** (from 8 or 11). Boot 2.7 runs well on Java 17, which keeps JDK problems
   (reflection, `--add-opens`, old libraries) separate from the Jakarta migration.
3. From there, follow this case study: **2.7 → 3.5 → 4.0 → 4.2**.

### Things that slow 2.1 projects down

- **Spring Cloud:** each Boot version needs its matching release train (2.1 with Greenwich, 2.7 with 2021.0.x,
  3.5 with 2025.0.x). The Netflix stack (Hystrix, Zuul, Ribbon) was removed, so it has to be replaced by
  Resilience4j, Spring Cloud Gateway and Spring Cloud LoadBalancer. This is often the most expensive part.
- **In-house libraries and custom starters** must be upgraded in step with every hop.
- **JUnit 4 tests:** migrate them to JUnit 5 while still on 2.x, not during the 3.x upgrade.
