# Upgrade write-up: Spring Boot 4.0 → 4.2

Branch `upgrade/4.0-to-4.2`, starting from tag `v4.0` (see [`upgrade-4.0.md`](upgrade-4.0.md)). This is the
minor-version hop after the 3.5 → 4.0 major step. (A direct 3.5 → 4.2 upgrade is done separately on `upgrade/4.2`.)

## Versions

| | 4.0 | 4.2 |
|---|---|---|
| Spring Boot | 4.0.10 | 4.2.0 |
| Spring Framework | 7.0.11 | 7.1.0 |
| Spring Security | 7.0.9 | 7.2.0 |
| Spring Batch | 6.0.6 | 6.1.0 |
| Spring Kafka | 4.0.9 | 4.2.0 |
| Spring Data | 2025.1.9 | 2026.1.0 |
| Hibernate ORM | 7.2.25 | 7.4.15 |
| Hibernate Validator | 9.0.3 | 9.1.6 |
| Flyway | 11.14.1 | **12.11.0** |
| Apache HttpClient | 5.5.2 | 5.6.5 |
| springdoc-openapi | 3.0.3 | 3.2.1 |
| Jackson / Testcontainers / Tomcat | 3.1.8 / 2.0.5 / 11.0.27 | unchanged |

## How the upgrade was done

1. **Checked the risky components before bumping.**
   - Spring Batch 6.1 sources: the PostgreSQL schema, `JobParameter.toString()` and `DefaultJobKeyGenerator`
     are unchanged, and there is no 6.1 migration script. So `V4` and the `JOB_KEY` format still hold.
     `JacksonExecutionContextStringSerializer` only gained a `JsonMapper.Builder` constructor, and the one that
     `BatchContextSerializers` uses is still there.
   - springdoc: 3.2.1 is the release built on Boot 4.2.0.
2. **Version bump.** It compiled and `mvn verify` was green straight away, so nothing removed in 4.1/4.2 was
   in use. A 4.1 checkpoint would only have shown the same warnings earlier, so it was skipped.
3. **Cleared every deprecation warning** (`-Dmaven.compiler.showDeprecation=true`). All of them are
   "for removal", in 4.3/4.4 or in Spring Framework 8.
4. **Runtime log** for new warnings (Hibernate Validator HV000271).
5. **The real application against a 4.0 database.** The `v4.0` jar ran the low-stock job on a scratch PostgreSQL,
   then the 4.2 jar (with `spring-boot-properties-migrator`) was started on the same database:
   - Flyway 12 accepted the V1–V4 history with no warning.
   - The date run on 4.0 returned 409, and a new date completed, then returned 409 on the second run.
   - Health, Swagger UI, `/v3/api-docs`, Prometheus, `/api/products/` and nested validation all worked.
   - The properties migrator reported nothing.

Result: `mvn verify` green (23 unit + 7 integration tests), no deprecation warnings in main or test code.

## Summary

| # | Problem | How it showed up | Commit |
|---|---|---|---|
| 1 | Version bump | — (green) | `5b9a784` |
| 2 | `KafkaProperties.build*Properties()` | deprecated in 4.2, removal in 4.4 | `ea60931` |
| 3 | `RestTemplate` / `RestTemplateBuilder` | deprecated (Framework 7.1 / Boot 4.2), removal in 8.0 / 4.4 | `25a94b8` |
| 4 | `@Valid` on `List` | runtime warning HV000271 (Hibernate Validator 9.1) | `0a567b3` |
| 5 | `TestRestTemplate` | deprecated in 4.2, removal in 4.4 | `bd26789` |

## The changes

### 2. Kafka client configuration
- `KafkaProperties.buildConsumerProperties()` / `buildProducerProperties()` → 
  `KafkaConfigBuilder.of(properties).consumer().withConnectionDetails(connectionDetails).build()`. This is what
  Boot's own factories now use, and it also applies `KafkaConnectionDetails`
  (for example from `@ServiceConnection`).

### 3. RestTemplate → RestClient
- `RestTemplateConfig` → `SupplierRestClientConfig`, and `SupplierClient` now uses `RestClient`. 404 is still
  mapped to `NotFoundException` (`HttpClientErrorException.NotFound`).
- **Trap:** the obvious port, `builder.requestFactory(new HttpComponentsClientHttpRequestFactory(httpClient))`,
  compiles and works in production. But it replaces the request factory that `@RestClientTest` had just bound
  to `MockRestServiceServer`, so the test would call the real network. The RestTemplate version did not have
  this problem, because `RestTemplateBuilder` applies its customizers at `build()` time.
- **Fix:**
  - The pool (20 connections) and the four timeouts from `app.supplier.timeout-ms` are a
    `ClientHttpRequestFactoryBuilder` bean (`ClientHttpRequestFactoryBuilder.httpComponents()` with
    customizers). Boot uses this bean for every `RestClient.Builder`, and the customizers run after
    `spring.http.clients.*`.
  - The config only sets `baseUrl`.
- `MockRestServiceServer` for `RestClient` does not strip the base URL the way the RestTemplate one stripped
  `rootUri`, so `SupplierClientTest` now expects `http://supplier.test/prices/...`.
- `SupplierClientHttpTest` calls a real local HTTP server (JDK `HttpServer`) through Boot's RestClient wiring.
  It fails if the supplier timeout is not applied: this was checked by removing the bean, after which the slow
  call hung for 3 seconds.

### 4. `@Valid` on a container
- On the first request, Hibernate Validator 9.1 logs *"HV000271: Using `@Valid` on a container
  (java.util.List) is deprecated"* for `SalesOrderRequest.lines`, and likewise for `PurchaseOrderRequest`.
- **Fix:** `List<@Valid Line>`. `OrderRequestValidationTest` checks that `lines[0].sku`, `lines[0].quantity` and
  `lines[0].unitPrice.amount` are still validated.

### 5. TestRestTemplate → RestTestClient
- `SalesOrderFlowIT` uses Spring Framework's `RestTestClient` (`@AutoConfigureRestTestClient`), with HTTP Basic
  set through `mutate().defaultHeaders(..)`, and asserts the status codes explicitly.

## Still open (unchanged from 4.0)
- The `PageImpl` serialization warning (API decision).
- `LowStockJobIT` Kafka connection warnings (present since 3.5).
