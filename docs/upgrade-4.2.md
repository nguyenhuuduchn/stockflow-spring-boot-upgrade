# Upgrade write-up: Spring Boot 3.5 → 4.2

Branch `upgrade/4.2`, starting from tag `v3.5`. It uses the same method as the
[3.5 write-up](upgrade-3.5.md): one commit per problem, and each commit message records the real symptom,
cause and fix.

## Versions

| | 3.5 | 4.2 |
|---|---|---|
| Spring Boot | 3.5.16 | 4.2.0 |
| Java (release) | 17 | 17 (Boot 4's minimum) |
| Spring Framework | 6.2.19 | 7.1.0 |
| Hibernate ORM / Validator | 6.6.53 / 8.0.3 | 7.4.15 / 9.1.6 |
| Spring Security | 6.5.11 | 7.2.0 |
| Spring Data | 2025.0.13 | 2026.1.0 |
| Spring Batch | 5.2.6 | 6.1.0 |
| Spring Kafka | 3.3.16 | 4.2.0 |
| Jackson | 2.21 (`com.fasterxml.jackson`) | 3.1.8 (`tools.jackson`) |
| Flyway | 11.7.2 | 12.11.0 |
| Web server | Undertow 2.3.24 | Tomcat 11.0.27 |
| HTTP client | RestTemplate + HttpClient 5.5.2 | RestClient + HttpClient 5.6.5 |
| springdoc-openapi | 2.10.1 | 3.2.1 |
| Testcontainers | 1.21.4 | 2.0.5 |
| JUnit Jupiter | 5.12.2 | 6.1.3 |

## How the upgrade was done

1. **Two preparation commits on Boot 3.5** (both green): `PathPatternParser` (#13), then Tomcat instead of
   Undertow (#14). They keep server and path-matching changes separate from the Boot 4 bump.
2. **Version bump alone** (red), then one commit per problem in the order they appeared: POM, main code,
   test code, then startup failures. The build was red from `9adc517` to `40c70ad`.
3. **Always `mvn clean`.** An incremental build kept the old compiled test classes and reported a successful
   test compile while the test sources were actually broken.
4. **Rehearsal on a real 3.5 database.** The 3.5 build started on a scratch database. It ran the batch job,
   confirmed orders, and published one more Kafka event with its listener switched off, so 4.2 had to consume
   it. Then 4.2 started on the same database and consumer group.
5. **Silent changes** found on the running app (JSON shape, logs), plus `spring-boot-properties-migrator` and
   the deprecation warnings. The branch ends with **no deprecation warnings** in main or test code.
6. **OpenRewrite comparison:** the newest rewrite-spring (6.37.1) has **no recipe for 4.1 or 4.2**, only
   `UpgradeSpringBoot_4_0`. That recipe was run on a throwaway copy of `v3.5` and nothing from it was
   committed. Its result is in the "OpenRewrite" line of each item below.

Result:
- `mvn clean verify` green (14 unit + 7 integration tests).
- The app starts with `docker compose up -d && mvn spring-boot:run`, also on the existing 3.5 dev database
  (Flyway V4).
- Swagger UI loads, and REST responses and Kafka events have the same JSON shape as on 3.5.

## Summary

| # | Problem | How it showed up | Fixed in | OpenRewrite 4.0 |
|---|---|---|---|---|
| 13 | `ant_path_matcher` | (prepared on 3.5) | `c726787` | ❌ left it |
| 14 | Undertow removed | (prepared on 3.5) | `cb9ad01` | ❌ **pinned Undertow 3.5.16** |
| — | Testcontainers 2 module names | POM does not load | `a58149e` | ✅ yes |
| 17 | modular starters (main) | compile error | `efe9cb8` | ⚠️ partly (kept `-batch`) |
| — | Spring Batch 6 packages, `JobOperator` | compile error | `5c3ea8a` | ⚠️ imports yes, still calls deprecated `run()` |
| 15 | Jackson 3: Money module, `JacksonConfig` | compile error + **silent** | `9b63510` | ⚠️ Money yes, **`JacksonConfig` does not compile** |
| 17 | modular test slices, `TestRestTemplate` | compile error (after `clean`) | `9f36008` | ⚠️ starters only |
| — | Batch 6 test utilities | compile error | `77057b0` | ❌ no |
| 15 | Kafka on Jackson 3 | startup failure | `1ee8d67` | ⚠️ serializers yes, **does not compile**, kept deprecated property building |
| — | springdoc 2.x on Boot 4 | startup failure | `3aefd50` | ✅ 3.0.3 (for Boot 4.0) |
| 15 | Batch context serializer on Jackson 3 | startup failure | `40c70ad` | ❌ no |
| — | Jackson 3 alphabetical property order | **silent** | `2789fcc` | ❌ no |
| — | Batch 5 → 6 metadata in existing DBs | **only on an existing database** | `491bb67` | ❌ no |
| 17 | `RestTemplate` deprecated for removal | deprecation warning | `2934eb2` | ❌ no |
| 17 | `TestRestTemplate`, TC `PostgreSQLContainer` | deprecation warning | `8573e6f` | ❌ no |
| — | Batch 6 chunk builder | deprecation warning | `cba9c56` | ❌ no |
| — | Jackson 3 creator properties first | **silent** | `2dd9d7a` | ❌ no |
| — | `@Valid` on a container | startup log warning | `30c76a0` | ❌ no |
| — | Jackson 3 getter names (`getECommerce()`, `getxSource()`) | **silent** (none in StockFlow's DTOs) | `de86a9b` | ❌ no |

## The problems

### #13 `ant_path_matcher` (prepared on 3.5)
- **Fix:** remove `spring.mvc.pathmatch.matching-strategy`, so the default `PathPatternParser` is used.
  The only incompatibility to look for is `**` in the middle of a pattern, and there was none.
- **OpenRewrite:** left the property.

### #14 Undertow (prepared on 3.5)
- **Cause:** Boot 4 drops Undertow, which does not support Servlet 6.1 (Jakarta EE 11).
- **Fix:** default Tomcat. There was no Undertow-specific code. Verified on the running app: Swagger,
  actuator, trailing slash, security, `X-Request-Id` and the batch job all work.
- **OpenRewrite:** added a `dependencyManagement` entry pinning `spring-boot-starter-undertow` to **3.5.16**,
  which keeps a Servlet 6.0 server on a Servlet 6.1 stack.

### Testcontainers 2 module names (extra)
- **Symptom:** `'dependencies.dependency.version' for org.testcontainers:postgresql:jar is missing.`
- **Fix:** `testcontainers-postgresql`, `testcontainers-kafka`, `testcontainers-junit-jupiter`. Watch out with
  search and replace: the JDBC driver `org.postgresql:postgresql` keeps its name.
- **OpenRewrite:** yes.

### #17 Modular starters: main code
- **Symptom:** `package org.springframework.boot.autoconfigure.kafka does not exist`,
  `package org.springframework.boot.web.client does not exist`.
- **Cause:** Boot 4 splits auto-configuration into one module per technology, and a module is only on the
  classpath through its starter. A bare `spring-kafka` or `flyway-core` no longer brings any auto-configuration.
- **Fix:** use the per-technology starters:
  - `spring-boot-starter-webmvc`, `-flyway`, `-kafka`, `-restclient`
  - **`-batch-jdbc`**: in 4.2 `-batch` has no JDBC job repository (`spring-boot-batch-jdbc`)
  - test starters `-webmvc-test`, `-data-jpa-test`, `-restclient-test`, `-jackson-test`, `-kafka-test`,
    `-batch-jdbc-test`, `-security-test`

  New packages: `org.springframework.boot.kafka.autoconfigure.KafkaProperties` and
  `org.springframework.boot.restclient.RestTemplateBuilder`. `spring-boot-starter-classic` was not used, because
  it only postpones the change.
- **OpenRewrite:** switched web, flyway, kafka and restclient, and added three test starters. It kept
  `spring-boot-starter-batch`, though, which in 4.2 means no JDBC job repository.

### Spring Batch 6 packages and `JobOperator` (extra)
- **Symptom:** `package org.springframework.batch.item does not exist`;
  `cannot find symbol: class Job (package org.springframework.batch.core)`.
- **Fix:** move the imports to their new packages:
  - `core.job.Job`, `core.step.Step`
  - `core.job.parameters.*`; `JobParametersInvalidException` is renamed `InvalidJobParametersException`
  - `core.launch.Job*Exception`
  - `org.springframework.batch.infrastructure.item.*`

  `JobLauncher` is deprecated, so inject `JobOperator` and call `start(job, parameters)`.
- **OpenRewrite:** fixed the imports and changed the field type to `JobOperator`, but kept the name
  `jobLauncher` and the deprecated `run(...)` call.

### #15 Jackson 3, part 1: Money module and `JacksonConfig`
- **Symptom:** `package org.springframework.boot.autoconfigure.jackson does not exist`
  (`Jackson2ObjectMapperBuilderCustomizer`).
- **The quieter trap:** `MoneySerializer`/`MoneyDeserializer` still compiled, because springdoc 2.x kept
  `jackson-databind` 2.21 on the classpath. Boot 4's `JsonMapper` would simply have ignored the Jackson 2
  module, and `Money` would have lost its `{"amount":"12.50","currency":"USD"}` format.
- **Fix:** `ValueSerializer`/`ValueDeserializer`, `SerializationContext`, `writeStringProperty`,
  `context.readTree`, `asString()`, `tools.jackson...SimpleModule`, and `JsonMapperBuilderCustomizer` with
  `DateTimeFeature`. Annotations stay in `com.fasterxml.jackson.annotation`.
- **OpenRewrite:** ported the Money classes correctly, but kept `Jackson2ObjectMapperBuilderCustomizer` in
  `JacksonConfig`, so its output **does not compile**.

### #17 Modular starters: tests
- **Symptom (only after `mvn clean`):** `package org.springframework.boot.test.autoconfigure.web.servlet does not exist`
  (and `...orm.jpa`, `...web.client`, `org.springframework.boot.test.web.client`).
- **Fix:** `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, `...data.jpa.test.autoconfigure.DataJpaTest`,
  `...jdbc.test.autoconfigure.AutoConfigureTestDatabase`, `...restclient.test.autoconfigure.RestClientTest`.
  `@JsonTest` did not move.

### Batch 6 test utilities (extra)
- **Fix:** `JobLauncherTestUtils` (deprecated) is replaced by `JobOperatorTestUtils.startJob(parameters)`.

### #15 Jackson 3, part 2: Kafka
- **Symptom:** `Parameter 1 of method orderEventProducerFactory ... required a bean of type
  'com.fasterxml.jackson.databind.ObjectMapper' that could not be found.` On top of that, deprecation warnings
  on `JsonSerializer`/`JsonDeserializer` and on `KafkaProperties.buildProducerProperties()`
  (since 4.2.0, for removal).
- **Fix:** let Boot create the producer/consumer factories, `KafkaTemplate` and the listener container factory,
  and only plug in `JacksonJsonSerializer` / `ErrorHandlingDeserializer(JacksonJsonDeserializer)` through
  `DefaultKafkaProducerFactoryCustomizer` / `DefaultKafkaConsumerFactoryCustomizer`. Building factories from
  properties also bypassed `KafkaConnectionDetails`.
- **Verified:** 4.2 consumed an event published by 3.5.
- **OpenRewrite:** switched to the Jackson 3 serializers but kept the deprecated property building, and
  passes a `tools.jackson` `ObjectMapper` to constructors that only take a `JsonMapper`. That is a second compile
  error (`cannot infer type arguments for JacksonJsonSerializer<>`), hidden behind the `JacksonConfig` one until
  that is fixed.

### springdoc 2.x (extra)
- **Symptom:** `Error creating bean with name 'swaggerWebMvcConfigurer'`,
  `ClassNotFoundException: org.springframework.boot.autoconfigure.web.servlet.WebMvcProperties`.
- **Fix:** springdoc 3.2.1 (built against Boot 4.2.0).
- **OpenRewrite:** 3.0.3 (built for Boot 4.0).

### #15 Jackson 3, part 3: Batch execution context
- **Symptom:** `NoClassDefFoundError: com/fasterxml/jackson/datatype/jsr310/JavaTimeModule` from the
  `executionContextSerializer` bean. Jackson 2 left the classpath with springdoc 2.x.
- **Fix:** `JacksonExecutionContextStringSerializer` (Jackson 3).
- **Verified:** it reads contexts written by 3.5, e.g. `{"@class":"java.util.HashMap", ...,
  "lowStockWriter.current.count":["java.lang.Long",343]}`, and `getLong()` still works. So a failed 3.5 job
  can still be restarted. The old `@class` entry becomes a harmless extra key.

### Jackson 3 property order (extra, silent)
- **Symptom:** every test green, but responses changed from
  `{"id":71,"customerName":...}` to `{"createdAt":...,"customerName":...,"id":71,...}`.
- **Cause:** `MapperFeature.SORT_PROPERTIES_ALPHABETICALLY` is on by default in Jackson 3.
- **Fix:** disable it in `JacksonConfig`, plus a test that fails without the fix (JSON equality ignores order).
  This applies to Kafka events too.

### Spring Batch 5 → 6 metadata in an existing database (extra)
- **Symptom:** re-running a date that 3.5 already reported gives `500`:
  `duplicate key value violates unique constraint "batch_job_instance_pkey"`.
- **Causes:**
  - Batch 6 renamed `BATCH_JOB_SEQ` to `BATCH_JOB_INSTANCE_SEQ`. `initialize-schema` then created a new empty
    sequence starting at 1, which hands out ids that already exist.
  - `JOB_KEY` changed again, to the md5 of the concatenated
    `JobParameter{name='date', value=..., type=class java.lang.String, identifying=true}`. The formula was read
    from the bytecode and checked against a real key.
- **Fix:** `V4__spring_batch_6_metadata.sql`. It only runs while `BATCH_JOB_SEQ` exists. It drops the empty
  new sequence, renames the old one (the official `migration/6.0` script), and recomputes `JOB_KEY`.
- **Verified:** old date → 409, new date → `COMPLETED` then 409, ids continue. It was also applied to the
  real dev database.

### #17 `RestTemplate` deprecated for removal
- **Symptom:** `RestTemplate` is `@Deprecated(since = "7.1", forRemoval = true)`, and so is Boot's
  `RestTemplateBuilder`.
- **Fix:**
  - `RestClientConfig` provides a `RestClient` built from Boot's `RestClient.Builder` with `baseUrl`.
  - Boot builds the HttpClient 5 request factory (`spring.http.clients.imperative.factory=http-components`,
    timeouts from `spring.http.clients.*`, fed by the unchanged `app.supplier.timeout-ms`). A
    `ClientHttpRequestFactoryBuilderCustomizer` keeps the pool size.
  - Building the factory in application code would replace the `MockRestServiceServer` binding.
  - Expected URIs in `SupplierClientTest` are absolute again: Boot strips `rootUri` but not `baseUrl`.
- **OpenRewrite:** no (only moved the `RestTemplateBuilder` import).

### `TestRestTemplate` and the Testcontainers 1.x API (extra)
- **Fix:** Spring Framework 7's `RestTestClient` (`@AutoConfigureRestTestClient`), and
  `org.testcontainers.postgresql.PostgreSQLContainer` (no longer generic).

### Batch 6 chunk-oriented step (extra)
- **Symptom:** `chunk(int, PlatformTransactionManager)` deprecated for removal.
- **Fix:** `chunk(100).transactionManager(tm)`, which uses Batch 6's new `ChunkOrientedStep`. Same CSV output.

### Jackson 3 creator properties (extra, silent)
- **Symptom:** after the order fix, error bodies still moved `timestamp` from first to last.
- **Cause:** Jackson 3 has parameter names built in, so `ErrorResponse(status, code, message, path)` became a
  creator, and `SORT_CREATOR_PROPERTIES_FIRST` moves its parameters to the front.
- **Fix:** disable `SORT_CREATOR_PROPERTIES_FIRST`, plus a test that fails without the fix.

### Jackson 3 getter names (extra, silent)
- **Symptom:** none in StockFlow, whose DTOs have plain names. On a larger code base the same upgrade renamed
  94 properties, and only a direct old-jar/new-jar comparison of every DTO found them.
- **Cause:** Jackson 3 always uses standard bean naming. `getECommerce()` is `"ECommerce"` (Jackson 2:
  `"ecommerce"`), `getURL()` is `"URL"` (`"url"`). A lower-case letter right after `get`/`set` is no longer an
  accessor: `getxSource()`/`setxSource()` disappear from the JSON, in both directions.
  `spring.jackson.use-jackson2-defaults` restores the order and the reading rules, but not the names.
- **Fix:** `LegacyAccessorNaming` (Jackson 2's naming rule) registered in `JacksonConfig`.
  `AccessorNamingJsonTest` writes and reads such getters; both tests fail without the strategy.

### `@Valid` on a container (extra)
- **Symptom:** `HV000271: Using @Valid on a container (java.util.List) is deprecated.`
- **Fix:** `List<@Valid Line>`. Nested errors (`lines[0].quantity`) verified on the running app.

## Seen, not changed
- `/actuator/health` now also lists `"groups":["liveness","readiness"]` (probes are on by default). `status`
  is unchanged.
- **Open decision (from 3.5):** `Serializing PageImpl instances as-is is not supported` still appears (now
  from `SpringDataJackson3Configuration`). Switching to `VIA_DTO` changes the JSON of `GET /api/products`.
- No problems were found with Hibernate 7 or Spring Security 7. The entity mappings, the shared
  `hibernate_sequence`, the JSON column and the lambda security DSL from the 3.5 upgrade work unchanged.

## OpenRewrite in one paragraph

There is no recipe for 4.1/4.2 yet. `UpgradeSpringBoot_4_0` targets Boot 4.0.10. Its output **does not
compile**: first `JacksonConfig`, and then, once that is fixed, both Kafka configs. It also does two things
that are wrong on Boot 4:
- it pins Undertow 3.5.16;
- it keeps `spring-boot-starter-batch`, which has no JDBC job repository.

It did port the Money (de)serializers, the Batch imports, the starter renames for web/flyway/kafka, and the
Testcontainers module names, and it even switched `@Query(nativeQuery = true)` to `@NativeQuery`. It did nothing
for:
- the moved test-slice packages;
- the Jackson 3 behaviour changes (property order, creators);
- the deprecated `RestTemplate`/`TestRestTemplate`;
- the Batch metadata in existing databases.

The most expensive problems in this hop were the ones no tool reports: JSON shape changes and database state.
