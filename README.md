# StockFlow — Spring Boot 2.7 baseline

Warehouse inventory and order fulfillment sample, built **on purpose** with Spring Boot 2.7 APIs so it can be
upgraded step by step to 3.5 and 4.2 (see [Why this code looks old](#why-this-code-looks-old)).

Before upgrading your own project, audit it first: [`AUDIT-PROMPT.md`](AUDIT-PROMPT.md) is a copy-paste prompt for
an AI coding agent, with the result it produces on this repo. Then follow the one-page
[`MIGRATION-CHECKLIST.md`](MIGRATION-CHECKLIST.md): greps, route, the loop for every hop, silent traps, handover.

Stack: Spring Boot 2.7.18, Java 11, Undertow, Spring Data JPA (Hibernate 5.6) + PostgreSQL + Flyway,
Spring Kafka 2.9, Spring Batch 4.3, Spring Security 5.7 (WebSecurityConfigurerAdapter), RestTemplate + Apache
HttpClient 4, MapStruct + Lombok, springdoc-openapi 1.7, Actuator + Prometheus.

## How to run

Prerequisites: JDK 11+ (built with `--release 11`), Maven 3.8+, Docker.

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

The failsafe plugin passes `-Dapi.version=1.44` so Testcontainers 1.19.8 can talk to Docker Engine 29+
(which no longer accepts the API version 1.32 that this Testcontainers version defaults to).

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
  (`AuditLogger`, created by the `AuditAutoConfiguration` from `spring.factories`, logs each one).
- Every sales-order status change publishes an `OrderEvent` to `stockflow.order-events` after the transaction
  commits. `OrderEventListener` consumes it and, for `CONFIRMED` events, writes an audit `StockMovement` with
  reference `EVT-SO-<id>-CONFIRMED` (idempotent on redelivery).
- `lowStockReportJob` (Spring Batch) reads stock items with `quantity <= reorderLevel` through a
  `JpaPagingItemReader` and writes a CSV.
- `SupplierClient` fetches `GET {app.supplier.base-url}/prices/{sku}` with `RestTemplate`.
- Every response carries an `X-Request-Id` header; the same id appears in log lines (MDC).

## Why this code looks old

It is meant to. This repository is the **2.7 baseline** of an upgrade case study (2.7 → 3.5 → 4.2), so it
deliberately uses APIs that break during the upgrade: `javax.*`, Java 11, `WebSecurityConfigurerAdapter`,
`@TypeDef`/hibernate-types-55, a shared `hibernate_sequence`, `spring.factories` auto-configuration,
`@ConstructorBinding`, trailing-slash matching, HttpClient 4, the old Prometheus property, `ListenableFuture`
callbacks in Kafka, `JobBuilderFactory`/`StepBuilderFactory`, `ant_path_matcher`, Undertow, Jackson 2
serializers, `@MockBean` and the classic starters.

The full list — what breaks, at which version, and in which file — is section 9 (“Intentional upgrade traps”)
of [`stockflow-spring-boot-2.7-spec.md`](stockflow-spring-boot-2.7-spec.md). Please do not “fix” them on this
baseline; each one is handled on the `upgrade/3.5` and `upgrade/4.2` branches.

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
| 2.6 | Circular bean references are prohibited by default. Spring MVC switches to `PathPatternParser` (the reason this project sets `ant_path_matcher`, trap #13) |
| 2.7 | `AutoConfiguration.imports` and `@AutoConfiguration` are introduced. Spring Security 5.7 deprecates `WebSecurityConfigurerAdapter`. Flyway 8, H2 2.x |

### Suggested path

1. **2.1 → 2.3 → 2.5 → 2.7.** At each step add `spring-boot-properties-migrator`, run the tests and clear the
   deprecation warnings. On a large codebase, go one minor version at a time. OpenRewrite has a recipe per
   version (`org.openrewrite.java.spring.boot2.UpgradeSpringBoot_2_x`).
2. **On 2.7, move the JDK to 17 first** (from 8 or 11). Boot 2.7 runs well on Java 17, which keeps JDK problems
   (reflection, `--add-opens`, old libraries) separate from the Jakarta migration.
3. From there, follow this case study: **2.7 → 3.5 → 4.2**.

### Things that slow 2.1 projects down

- **Spring Cloud:** each Boot version needs its matching release train (2.1 with Greenwich, 2.7 with 2021.0.x,
  3.5 with 2025.0.x). The Netflix stack (Hystrix, Zuul, Ribbon) was removed, so it has to be replaced by
  Resilience4j, Spring Cloud Gateway and Spring Cloud LoadBalancer. This is often the most expensive part.
- **In-house libraries and custom starters** must be upgraded in step with every hop.
- **JUnit 4 tests:** migrate them to JUnit 5 while still on 2.x, not during the 3.x upgrade.
