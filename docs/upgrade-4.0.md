# Upgrade write-up: Spring Boot 3.5 → 4.0

Branch `upgrade/4.0`, starting from `upgrade/3.5` (`b49eee8`). Spring Boot 4.0 is a stepping stone: its open
source support ends on 2026-12-31, so the next hop is 4.0 → 4.2. As on the 3.5 branch, each problem is one commit
whose message records the symptom, the cause and the fix.

## Versions

| | 3.5 | 4.0 |
|---|---|---|
| Spring Boot | 3.5.16 | 4.0.10 |
| Java (release) | 17 | 17 |
| Spring Framework | 6.2.x | 7.0.11 |
| Hibernate ORM | 6.6.x | 7.2.25 |
| Spring Security | 6.5.x | 7.0.9 |
| Spring Batch | 5.2.6 | 6.0.6 |
| Spring Kafka | 3.3.x | 4.0.9 |
| Jackson (application JSON) | 2.x (`com.fasterxml.jackson`) | 3.1.8 (`tools.jackson`) |
| Flyway | 11.7.2 | 11.14.1 |
| Web server | Undertow | Tomcat 11.0.27 |
| springdoc-openapi | 2.10.1 | 3.0.3 |
| Testcontainers | 1.21.4 | 2.0.5 |

Jackson 2 (`jackson-databind` 2.21.8) is still on the classpath, but only because Flyway uses it. No application
code uses it any more.

## How the upgrade was done

1. **Version bump with the modular starters** (red), then one commit per problem, in the order the compiler
   reported them.
2. **`mvn verify`** (19 unit + 7 integration tests), compiled with `-Dmaven.compiler.showDeprecation=true`.
   There are no deprecation warnings in main or test code.
3. **The real application against a 3.5 database.** Testcontainers always starts from an empty database, so it
   cannot find problems in existing data. The 3.5 jar was started on a scratch PostgreSQL, ran the low-stock
   job for two dates, and the database was dumped. The 4.0 jar was then started on a restore of that dump.
   This found the Spring Batch metadata problem (E3), which the test suite did not catch.
4. **Running app:** started with `spring-boot-properties-migrator` (no property reported). Health, Swagger UI,
   `/v3/api-docs`, Prometheus (as admin), trailing-slash URLs and the batch endpoint were all checked.
5. OpenRewrite was **not** run for this hop.

## Summary

| # | Problem | How it showed up | Fixed in |
|---|---|---|---|
| 14 | Undertow | removed in Boot 4 (no starter) | `cc1ecea` |
| 17 | classic starters → modular starters | compile errors (packages moved) | `cc1ecea`, `63e3e98`, `7fd3358` |
| 15 | Jackson 2 serializers → Jackson 3 | compile error | `62f0f5d` |
| 13 | `ant_path_matcher` | deprecated in Boot 4 | `9c5c6f0` |
| E1 | Spring Batch 6 packages, `JobLauncher`, legacy chunk model | compile error + runtime deprecation note | `2bf5c01` |
| E2 | ExecutionContext JSON format | **silent** (wrong data, no rollback) | `3b4ec1f` |
| E3 | Batch metadata: sequence rename + `JOB_KEY` format | **only on an existing database** (HTTP 500) | `33636ec` |
| E4 | Jackson 3 sorts JSON properties alphabetically | **silent** (every response reordered) | `62f0f5d` |
| E5 | Spring Kafka `JsonSerializer`/`JsonDeserializer` | deprecated | `9e7524c` |
| E6 | Test slices, `TestRestTemplate`, Testcontainers 2 | compile errors | `7fd3358` |
| E7 | springdoc 2.x | not compatible with Boot 4 | `cc1ecea` |

## The problems

### #14 Undertow
- **Symptom:** Boot 4 has no `spring-boot-starter-undertow`. Undertow does not support Servlet 6.1.
- **Fix:** `spring-boot-starter-webmvc` with its default Tomcat. Remove the Tomcat exclusion.

### #17 Modular starters
- **Symptom:** compile errors. Auto-configurations moved from `spring-boot-autoconfigure` into one module per
  technology, and some classes moved with them:
  `org.springframework.boot.autoconfigure.kafka.KafkaProperties` →
  `org.springframework.boot.kafka.autoconfigure.KafkaProperties`, and `RestTemplateBuilder` →
  `org.springframework.boot.restclient`.
- **Fix:** use the dedicated starters: `webmvc`, `flyway`, `kafka`, `batch-jdbc`, `restclient`.
  - `spring-boot-starter-flyway` replaces a bare `flyway-core`. Boot 4 auto-configures Flyway only through the
    `spring-boot-flyway` module.
  - `spring-boot-starter-batch-jdbc` replaces `spring-boot-starter-batch`. The plain starter does not configure
    a JDBC `JobRepository`.

  Both points were applied up front, following the Boot 4 module layout. They were not reproduced as failures.
- `spring-boot-starter-classic` / `spring-boot-starter-test-classic` would have avoided most package moves, but
  they exist to help with the migration. They were not used.

### #15 Jackson 3
- **Symptom:** compile errors in `json/*` and `JacksonConfig`.
- **Fix:**
  - `JsonSerializer`/`JsonDeserializer` → `ValueSerializer`/`ValueDeserializer` (`tools.jackson.databind`),
    with `SerializationContext` and unchecked `JacksonException`.
  - `writeStringField` → `writeStringProperty`; `asText()` → `asString()`; `parser.getCodec().readTree` →
    `context.readTree(parser)`.
  - `Jackson2ObjectMapperBuilderCustomizer` → `JsonMapperBuilderCustomizer`.
  - `WRITE_DATES_AS_TIMESTAMPS` moved to `DateTimeFeature`.
- Boot 4 still registers `JacksonModule` beans (`MoneyModule`) on its `JsonMapper`.

### E4 Jackson 3 property order (silent)
- **Symptom:** none in the tests. `isEqualToJson` and `jsonPath` ignore order. But the running app returned
  `{"active":..,"attributes":..,"id":..}` for a product. `ErrorResponse` started with `status` and moved
  `timestamp` to the end.
- **Cause:** Jackson 3 enables `MapperFeature.SORT_PROPERTIES_ALPHABETICALLY` by default, and
  `SORT_CREATOR_PROPERTIES_FIRST` puts constructor parameters first.
- **Fix:** both features are disabled in `JacksonConfig`. `ResponseJsonFormatTest` compares the exact strings.
  The order has no meaning in JSON, but clients or snapshot tests that compare strings would notice the change.

### #13 `ant_path_matcher`
- **Symptom:** `WebMvcProperties.MatchingStrategy.ANT_PATH_MATCHER` is deprecated in Boot 4.
- **Fix:** removed from `application.yml`. No mapping needed it. Trailing slashes are still handled by
  `TrailingSlashFilter`, and `ProductControllerTest.trailingSlashIsMatched` still passes.

### E1 Spring Batch 6 API
- **Symptom:** compile errors.
  - `Job`/`JobExecution` moved to `core.job`, `JobParameters*` to `core.job.parameters`, and `Step` to
    `core.step`.
  - `ItemProcessor`/readers/writers moved to `org.springframework.batch.infrastructure.item`.
  - The launch exceptions moved to `core.launch`.
  - `JobParametersInvalidException` is now `InvalidJobParametersException`.
- **Fix:**
  - The package moves above.
  - `JobLauncher` (deprecated) → `JobOperator.start(job, parameters)`.
  - `JobLauncherTestUtils` → `JobOperatorTestUtils.startJob(..)`.
- **Also:** the job log said *"The legacy implementation of the chunk-oriented processing model is deprecated as
  of Spring Batch 6.0 and will be removed in version 7.0"*. The compiler gave no warning, because
  `chunk(int, PlatformTransactionManager)` is not annotated as deprecated. Fix:
  `chunk(100).transactionManager(tm)`, which builds a `ChunkOrientedStep`.

### E2 ExecutionContext JSON format (silent)
- **Symptom:** `Jackson2ExecutionContextStringSerializer` (kept on 3.5 so the 2.7 rows stay readable) is
  deprecated in Batch 6. It also needs `jackson-datatype-jsr310`, which is no longer on the classpath.
- **Cause:** the Jackson 3 `JacksonExecutionContextStringSerializer` uses a different type-id layout by default.
  It reads old rows without an error, but it turns the root type id into a fake `"@class"` context entry. It also
  writes rows without that id, and the 3.5 version cannot read those rows back after a rollback.
- **Fix:** `BatchContextSerializers.jackson2Compatible()` builds the Jackson 3 serializer with the old layout
  (`DefaultTyping.NON_FINAL`, `@class` property). `BatchContextSerializersTest` uses a context string captured
  from the real 3.5 serializer.

### E3 Spring Batch 6 metadata in existing databases
- **Symptom:** the 4.0 jar on a 3.5 database returned **HTTP 500** for every `POST /api/admin/jobs/low-stock`:
  `DuplicateKeyException ... batch_job_instance_pkey`. Every test passed.
- **Cause, part 1:** Batch 6 renamed `BATCH_JOB_SEQ` to `BATCH_JOB_INSTANCE_SEQ`.
  `spring.batch.jdbc.initialize-schema=always` creates the new sequence empty, next to the old one, because
  `CREATE SEQUENCE` succeeds while the failing `CREATE TABLE`s are ignored. The new sequence then hands out
  ids that already exist.
- **Cause, part 2:** `JobParameter` is now a record, and `JOB_KEY` is the MD5 of its `toString()`
  (`JobParameter{name='date', value=..., type=class java.lang.String, identifying=true}`). Dates run on 3.5 were
  no longer found. Without part 1, they would have **run a second time** instead of returning 409.
- **Fix:** Flyway `V4__spring_batch_6_metadata.sql` does two things:
  - It renames the old sequence. If the new sequence already exists, it moves it past the old ids instead.
  - It recomputes `JOB_KEY` in the Batch 6 format. This is idempotent, and new databases are skipped.
- **Checked on a restored 3.5 dump** in two cases: a fresh 3.5 database, and one where a 4.0 build without V4
  had already created the empty sequence. In both, the dates run on 3.5 returned 409, a new date completed with
  the next id, and the dates run on 4.0 returned 409 the second time.

### E5 Spring Kafka 4
- `JsonSerializer`/`JsonDeserializer` (Jackson 2) are deprecated. They were replaced with
  `JacksonJsonSerializer`/`JacksonJsonDeserializer`, built with Boot's `JsonMapper` so that `MoneyModule` and ISO
  dates still apply. `SalesOrderFlowIT` covers the round trip through a real broker.

### E6 Tests
- `@WebMvcTest`, `@DataJpaTest`, `@AutoConfigureTestDatabase` and `@RestClientTest` moved into the technology
  modules. Each needs its `spring-boot-starter-*-test`. `@JsonTest` did not move.
- `TestRestTemplate` moved to `spring-boot-resttestclient` (`org.springframework.boot.resttestclient`). It is
  no longer auto-configured by `@SpringBootTest`, so the test needs `@AutoConfigureTestRestTemplate`.
- Testcontainers 2:
  - The artifacts are now `testcontainers-postgresql`, `testcontainers-kafka` and
    `testcontainers-junit-jupiter`.
  - `org.testcontainers.containers.PostgreSQLContainer` is deprecated in favour of the non-generic
    `org.testcontainers.postgresql.PostgreSQLContainer`.

### E7 springdoc
- springdoc 2.x targets Boot 3, and 3.0.x targets Boot 4. After moving to 3.0.3, Swagger UI and `/v3/api-docs`
  load.

## Still open (not changed on this branch)

- **`PageImpl` serialization warning** (Spring Data, already open on 3.5). Switching to `VIA_DTO` changes the JSON
  of `GET /api/products`.
- **`LowStockJobIT` logs Kafka connection warnings to `localhost:9092`.** `spring.kafka.listener.auto-startup=false`
  does not reach the custom `kafkaListenerContainerFactory`. This is the same on 3.5, so it is not a regression.
- **Jackson 2 is still on the classpath** through Flyway. Nothing in StockFlow uses it.
- **Things to re-check on the 4.2 hop:** the Batch metadata format (`V4`, `BatchContextSerializers`) and the
  Jackson defaults (`JacksonConfig`), if the managed Spring Batch or Jackson versions change.
