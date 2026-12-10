# Upgrade write-up: Spring Boot 2.7 → 3.5

Branch `upgrade/3.5`, starting from tag `v2.7-baseline`. Each trap from section 9 of the spec (and each extra
trap found on the way) is one commit whose message records the real symptom, the cause and the fix.

## Versions

| | 2.7 baseline | 3.5 |
|---|---|---|
| Spring Boot | 2.7.18 | 3.5.16 |
| Java (release) | 11 | 17 |
| Spring Framework | 5.3.31 | 6.2.19 |
| Hibernate ORM | 5.6.15 | 6.6.53 |
| Spring Security | 5.7.11 | 6.5.11 |
| Spring Batch | 4.3.10 | 5.2.6 |
| Spring Kafka | 2.8.11 | 3.3.16 |
| Flyway | 8.5.13 | 11.7.2 |
| Apache HttpClient | 4.5 | 5.5.2 |
| springdoc-openapi | 1.7.0 | 2.10.1 |
| Testcontainers | 1.19.8 (pinned) | 1.21.4 (Boot-managed) |
| JSON column type | hibernate-types-55 2.21.1 | Hibernate built-in (`SqlTypes.JSON`) |

Note: the spec says Spring Kafka 2.9.x for the baseline, but Boot 2.7.18 actually manages 2.8.11.

## How the upgrade was done

1. **Java 17 first, still on Boot 2.7** (green). Keeps JDK problems apart from the Jakarta move.
2. **Version bump alone** (red), then **one commit per compile-blocking trap**, in the order the compiler
   reported them. The build was red from the bump until the `HttpStatusCode` fix: that is deliberate, so every
   trap has its own commit and its own error message.
3. **`mvn verify`** for test and runtime failures.
4. **The real application against a 2.7 database.** The test suite cannot see upgrade problems in existing data,
   because Testcontainers always starts from an empty database. The 2.7 baseline was started on a scratch
   database, ran the batch job and confirmed an order. Then the 3.5 build was started on the same database.
   Three Batch problems only showed up this way.
5. **Silent traps** (no failure at all) found by checking the running app, `--debug` condition reports,
   `spring-boot-properties-migrator`, and the deprecation warnings (`-Dmaven.compiler.showDeprecation=true`).
6. **OpenRewrite comparison:** `org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_5`
   (rewrite-spring 6.37.1, rewrite-maven-plugin 6.46.1) was run on a throwaway copy of `v2.7-baseline`.
   Nothing from it was committed. Its result is in the "OpenRewrite" line of each trap below.

Result: `mvn verify` green (13 unit + 7 integration tests), no deprecation warnings in main or test code, the
app starts with `docker compose up -d && mvn spring-boot:run`, Swagger UI loads.

## Summary

| # | Trap | How it showed up | Fixed in | OpenRewrite |
|---|---|---|---|---|
| 1 | `javax.*` → `jakarta.*` | compile error | `88bfbaa` | ✅ yes |
| 2 | Java 11 → 17 | (prepared on 2.7) | `cff772e` | ✅ yes |
| 3 | `WebSecurityConfigurerAdapter` | compile error | `73666a0` | ⚠️ compiles, but **drops users, passwords and roles: the app no longer starts** |
| 4 | `@TypeDef` / hibernate-types-55 | compile error | `be5fb64` | ✅ yes (swapped to hypersistence-utils) |
| 5 | shared `hibernate_sequence` | startup failure (schema validation) | `7e8ea5a` | ❌ no |
| 6 | `spring.factories` auto-config | **silent** | `26b16eb` | ✅ yes (left the old file behind) |
| 7 | class-level `@ConstructorBinding` | compile error | `f702072` | ✅ yes |
| 8 | trailing slash `/api/products/` | test failure (404) | `e0b374d` | ❌ no |
| 9 | Apache HttpClient 4 | POM does not load | `b0ca714` | ⚠️ partial, **does not compile** |
| 10 | `management.metrics.export.prometheus.*` | **silent** | `509582e` | ✅ yes |
| 11 | `ListenableFutureCallback` in Kafka | compile error | `592e08a` | ✅ yes |
| 12 | `JobBuilderFactory` / `@EnableBatchProcessing` | compile error | `086650c` | ⚠️ builders yes, **kept `@EnableBatchProcessing`** |
| 13 | `ant_path_matcher` | still supported in 3.5 | (4.2 hop) | — |
| 14 | Undertow | still supported in 3.5 | (4.2 hop) | — |
| 15 | Jackson 2 serializers | still supported in 3.5 | (4.2 hop) | — |
| 16 | `@MockBean` | deprecation warning | `cb49038` | ❌ no |
| 17 | classic starters | still supported in 3.5 | (4.2 hop) | — |
| E1 | `ResponseEntityExceptionHandler` signatures | compile error | `872e905` | ⚠️ partial, **does not compile** |
| E2 | `@WebMvcTest` ignores `SecurityConfig` | test failure + **false positive** | `58290b9` | ❌ no |
| E3 | Flyway needs `flyway-database-postgresql` | startup failure | `04c12c5` | ✅ yes |
| E4 | Spring Batch 4 → 5 metadata in existing DBs | **only on an existing database** | `bf98ca9` | ❌ no |
| E5 | springdoc 1.x on Boot 3 | **silent** (Swagger 404) | `15722fe` | ✅ yes (2.8.17) |
| E6 | Testcontainers pin / Docker Engine 29 | (workaround in baseline) | `0d62a32` | ❌ no |

## The traps

### #2 Java 11 → 17
- **Symptom:** none yet; Boot 3 requires Java 17.
- **Fix:** `java.version` / `maven.compiler.release` 17 while still on Boot 2.7.18. No source change was needed,
  and `mvn verify` was green.
- **OpenRewrite:** yes.

### #9 Apache HttpClient 4
- **Symptom:** right after the bump, Maven cannot even read the POM:
  `'dependencies.dependency.version' for org.apache.httpcomponents:httpclient:jar is missing.`
- **Cause:** Spring Framework 6 dropped HttpClient 4. `HttpComponentsClientHttpRequestFactory` needs
  `httpclient5`, and Boot 3 only manages 5.x.
- **Fix:** `httpclient5`. Connect/socket timeouts move to `ConnectionConfig`, connection-request/response
  timeouts to `RequestConfig`, and the pool size to `PoolingHttpClientConnectionManagerBuilder`.
- **OpenRewrite:** changed the dependency and imports, but called `HttpClientBuilder.setMaxConnTotal(int)`, which
  does not exist in 5.x (compile error). It also used `RequestConfig.setConnectTimeout(long, TimeUnit)`, which is
  deprecated in 5.x. It also pinned `httpclient5.version` to 5.4.4, older than the 5.5.2 Boot manages.

### #1 `javax.*` → `jakarta.*`
- **Symptom:** `package javax.persistence does not exist`, `package javax.validation.constraints does not exist`
  (javac stopped at 100 errors).
- **Cause:** Boot 3 / Spring 6 are on Jakarta EE 9+. Hibernate 6, Hibernate Validator 8 and Servlet 6
  (Undertow 2.3) only ship `jakarta.*`.
- **Fix:** mechanical rename of 107 imports (77 persistence, 23 validation, 7 servlet).
- **OpenRewrite:** yes, nothing left behind.

### #4 `@TypeDef` / `@Type(type = "jsonb")`
- **Symptom:** `cannot find symbol: class TypeDef`;
  `annotation @org.hibernate.annotations.Type is missing a default value for the element 'value'`.
- **Cause:** Hibernate 6 removed `@TypeDef` and string-based `@Type`. hibernate-types-55 is for Hibernate 5 / javax.
- **Fix:** Hibernate 6's built-in JSON mapping, `@JdbcTypeCode(SqlTypes.JSON)` (stored as `jsonb`). The
  third-party dependency is removed rather than replaced.
- **OpenRewrite:** swapped to `hypersistence-utils-hibernate-63` with `@Type(JsonBinaryType.class)`. That is a
  valid alternative, but it keeps a dependency. It also reused the old `hibernate-types.version` property name.

### #7 `@ConstructorBinding` on the class
- **Symptom:** `cannot find symbol: class ConstructorBinding (package org.springframework.boot.context.properties)`.
- **Cause:** Boot 3 moved it to `...properties.bind` and only allows it on constructors. A single constructor is
  used implicitly, nested classes included.
- **Fix:** remove the annotation.
- **OpenRewrite:** yes.

### #3 `WebSecurityConfigurerAdapter`
- **Symptom:** `cannot find symbol: class WebSecurityConfigurerAdapter`;
  `method does not override or implement a method from a supertype`.
- **Cause:** Spring Security 6 removed the adapter, `authorizeRequests()`, `antMatchers()` and the `and()` style.
- **Fix:** a `SecurityFilterChain` bean (lambda DSL, `authorizeHttpRequests`, `requestMatchers`,
  `csrf(c -> c.ignoringRequestMatchers(...))`, `httpBasic(withDefaults())`) and an `InMemoryUserDetailsManager` bean.
  The access rules are unchanged.
- **OpenRewrite:** the filter chain was converted correctly, but the users became
  `new InMemoryUserDetailsManager(User.builder().username("admin").build())`: user `user` is gone, and so are all
  passwords and roles. It compiles, but a user without a password cannot be built, so the application no longer
  starts: `IllegalArgumentException: Cannot pass null or empty values to constructor` while creating the
  `InMemoryUserDetailsManager` bean. `@SpringBootTest` tests fail on context load; `@WebMvcTest` slice tests stay
  green because the slice does not load `SecurityConfig` (see E2). (Re-checked 2026-12-10 with a dryRun of
  rewrite-spring 6.37.1 on `v2.7-baseline`; an earlier version of this note said the users were lost silently.)

### #12 `JobBuilderFactory`, `StepBuilderFactory`, `@EnableBatchProcessing`
- **Symptom:** `cannot find symbol: class JobBuilderFactory` (and `StepBuilderFactory`).
- **Cause:** removed in Spring Batch 5.2. Builders now take the `JobRepository`, and `chunk()` takes the transaction
  manager. Also, in Boot 3 `@EnableBatchProcessing` makes Boot's batch auto-configuration **back off**. That
  would silently turn off `spring.batch.jdbc.initialize-schema`, so a new database gets no `BATCH_*` tables.
- **Fix:** `new JobBuilder(name, jobRepository)`, `new StepBuilder(name, jobRepository).chunk(100, transactionManager)`,
  and `@EnableBatchProcessing` removed.
- **OpenRewrite:** converted the builders but **kept `@EnableBatchProcessing`**.

### #11 `KafkaTemplate.send()` + `ListenableFutureCallback`
- **Symptom:** `cannot find symbol: method addCallback(...)  location: class java.util.concurrent.CompletableFuture<...>`.
- **Cause:** Spring Kafka 3 returns `CompletableFuture`. `ListenableFuture` is deprecated in Spring 6.
- **Fix:** `whenComplete((result, ex) -> ...)` with the same logging.
- **OpenRewrite:** yes.

### E1 `ResponseEntityExceptionHandler` hook signatures (extra)
- **Symptom:** `method does not override or implement a method from a supertype` on
  `handleMethodArgumentNotValid` and `handleExceptionInternal`.
- **Cause:** Spring 6 passes `HttpStatusCode` instead of `HttpStatus`. Without `@Override` the old methods would
  just silently stop being called. `HttpStatusCode` has no `name()`.
- **Fix:** new signatures. `HttpStatus.resolve(code)` keeps the same `code` values in `ErrorResponse`.
- **OpenRewrite:** changed the signatures but kept `status.name()`, which does not compile.

### E2 `@WebMvcTest` no longer loads `SecurityConfig` (extra)
- **Symptom:** `ProductControllerTest.returns400ForInvalidProduct`: `Status expected:<400> but was:<403>`.
- **Cause:** in Boot 2.7 a `WebSecurityConfigurerAdapter` subclass was included in the MVC slice. The new
  `SecurityConfig` is a plain `@Configuration`, so the slice used Boot's default security (CSRF on).
  `userCannotCreateProducts` (expects 403) kept passing **for the wrong reason**: a silent false positive.
- **Fix:** `@Import(SecurityConfig.class)` in the slice test.
- **OpenRewrite:** no.

### #8 Trailing-slash matching
- **Symptom:** `trailingSlashIsMatched`: `Status expected:<200> but was:<404>`, `NoResourceFoundException`.
- **Cause:** Spring 6 no longer matches `/api/products/` to `/api/products`.
- **Fix:** keep existing clients working: `TrailingSlashFilter` delegates to Spring 6.2's `UrlHandlerFilter` for
  `/api/**` and strips the slash before Spring Security and MVC see the request. The alternative,
  `setUseTrailingSlashMatch(true)`, is deprecated and gone in Spring 7. Dropping trailing-slash support is a
  client-facing decision for later: delete the filter.
- **OpenRewrite:** no.

### E3 Flyway database modules (extra)
- **Symptom:** every integration test: `FlywayException: Unsupported Database: PostgreSQL 15.20`.
- **Cause:** since Flyway 10, database support is in separate modules (Boot 3.5 uses Flyway 11).
- **Fix:** add `org.flywaydb:flyway-database-postgresql`.
- **OpenRewrite:** yes.

### #5 `GenerationType.AUTO` + shared `hibernate_sequence`
- **Symptom:** `Schema-validation: missing sequence [product_seq]`.
- **Cause:** Hibernate 6 maps `AUTO` to one sequence per entity (`<entity>_seq`) with allocation size 50.
- **Fix:** keep the schema, make the old behaviour explicit:
  `@GeneratedValue(strategy = SEQUENCE, generator = "hibernate_sequence")` +
  `@SequenceGenerator(sequenceName = "hibernate_sequence", allocationSize = 1)`. No migration is needed, and the
  2.7 build can still run on the same database during a rollback. Verified: new ids continue from the 2.7 data.
  Per-entity sequences (allocation 50 plus a migration that seeds each sequence above the current max id) are
  a possible later optimisation.
- **OpenRewrite:** no.

### E4 Spring Batch 4 metadata in an existing database (extra)
Invisible to the tests; found by starting 3.5 on a database the 2.7 build had used. Three layers, one after
the other:
1. `POST /api/admin/jobs/low-stock` → 500:
   `column "parameter_name" of relation "batch_job_execution_params" does not exist`.
   Batch 5 changed the metadata tables, and `initialize-schema` never upgrades existing tables.
2. After the official column migration, a date that 2.7 had already reported **ran again** instead of returning
   409. Batch 5 builds `JOB_KEY` from `JobParameter.toString()`, so Batch 4 instances are not recognised.
3. Then `IllegalArgumentException: Failed to deserialize object`,
   `IOException: Illegal base64 character 0x7b`. Batch 5's default `ExecutionContextSerializer` is Java
   serialization + Base64, while Batch 4 wrote JSON (`0x7b` is `{`).
- **Fix:** `V3__spring_batch_5_metadata.sql` runs the statements of spring-batch-core's
  `migration/5.0/migration-postgresql.sql` plus two things the official script does not do: it converts
  `STRING` → `java.lang.String`, and it recomputes `JOB_KEY` with the Batch 5 formula (checked against a key
  Batch 5 generated). The script only runs when the Batch 4 column `KEY_NAME` exists, so it is a no-op on new
  databases. An `ExecutionContextSerializer` bean (`Jackson2ExecutionContextStringSerializer`) keeps the JSON format.
- **Verified:** 2.7 runs the job and confirms an order → 3.5 on the same database: old date → 409, new date →
  `COMPLETED` then 409, the 2.7 order can be cancelled, and the Kafka event published by 2.7 is consumed by 3.5.
- **OpenRewrite:** no.

### E5 springdoc 1.x (extra)
- **Symptom:** build and tests green, but `/swagger-ui/index.html` and `/v3/api-docs` return 404.
- **Cause:** springdoc 1.x registers itself only through `spring.factories`, which Boot 3 ignores.
- **Fix:** `springdoc-openapi-starter-webmvc-ui` 2.10.1 (built against Boot 3.5.16).
- **OpenRewrite:** yes (2.8.17).

### #6 Auto-configuration via `META-INF/spring.factories`
- **Symptom:** none, which is the trap. Boot 3 ignores the `EnableAutoConfiguration` key, but audit logging
  kept working: the class is under the application's base package, Boot's `AutoConfigurationExcludeFilter` no
  longer excluded it, and component scanning registered it as a plain `@Configuration`. In a separate starter
  jar it would simply have disappeared.
- **Fix:** `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` and `@AutoConfiguration`.
  Verified with `--debug`: matched by default; with `app.audit.enabled=false` the report shows
  `@ConditionalOnProperty (app.audit.enabled) found different value`.
- **OpenRewrite:** yes, but left `spring.factories` in place.

### #10 `management.metrics.export.prometheus.enabled`
- **Symptom:** none at runtime (enabled is the default). `spring-boot-properties-migrator` reports
  `Key: management.metrics.export.prometheus.enabled ... Replacement: management.prometheus.metrics.export.enabled`.
  The old key is deprecated with level `error`, i.e. ignored.
- **Fix:** rename.
- **OpenRewrite:** yes.

### #16 `@MockBean`
- **Symptom:** `MockBean ... has been deprecated and marked for removal` (Boot 3.4+). It is removed in 4.0.
- **Fix:** `@MockitoBean` (Spring Framework 6.2).
- **OpenRewrite:** no (the 3.5 recipe left both usages).

### E6 Testcontainers (extra)
- The baseline pinned 1.19.8 through its own BOM import, which overrides Boot's managed version. It also needed
  `-Dapi.version=1.44` for Docker Engine 29.
- **Fix:** use Boot's 1.21.4, `org.testcontainers.kafka.KafkaContainer` (`apache/kafka:3.7.0`, as in
  docker-compose) instead of the deprecated Confluent `KafkaContainer`, and drop the `api.version` workaround
  (verified unnecessary with 1.21.4).
- **OpenRewrite:** no.

## Left for the 4.2 hop

Still supported, and not deprecated in 3.5:
- `ant_path_matcher` (#13)
- Undertow (#14)
- Jackson 2 serializers (#15)
- classic starters (#17)
- `Jackson2ExecutionContextStringSerializer`
- Spring Kafka's `JsonSerializer` / `JsonDeserializer`

Open decision: Spring Data 3.3+ logs
`Serializing PageImpl instances as-is is not supported, meaning that there is no guarantee about the stability of
the result`. Switching to `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)` changes the JSON shape
of `GET /api/products` (no more `pageable`/`sort` fields), so it is an API change for clients and was not made here.

## OpenRewrite in one paragraph

On this project the recipe did most of the mechanical work well: Jakarta, Java 17, properties, Kafka futures,
Batch builders, Flyway module, springdoc, auto-configuration imports. But its output **did not compile** (two
errors in HttpClient 5 and the exception handler). It also produced **compiling but wrong** code in two places:
the in-memory users lost every password and role, and `@EnableBatchProcessing` was kept, which turns off Boot's
batch auto-configuration. It did nothing for the problems that need a decision or data knowledge: sequences,
trailing slash, the `@WebMvcTest` security slice, and the Batch metadata in existing databases. Use it as a fast
first pass, then review every change and test against a copy of a real database.
