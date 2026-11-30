# StockFlow — Spring Boot 2.7 sample project (spec for Claude Code)

> **Mục đích (VN):** Project mẫu công khai để làm case study nâng cấp Spring Boot 2.7 → 3.5 → 4.2.
> Nghiệp vụ: quản lý kho và đơn hàng (warehouse inventory & order fulfillment) — cố tình KHÔNG dùng nghiệp vụ loyalty/ngân hàng để không giống bất kỳ dự án nào ở công ty.
> Project cố tình dùng nhiều API "kiểu cũ" sẽ vỡ khi nâng cấp (xem mục 9).
> Tạo trên máy cá nhân, tài khoản Git cá nhân, ngoài giờ làm.

---

## 0. Instructions for the coding agent

- Build exactly the project described below. Do **not** modernise anything: the old APIs are intentional (they are the upgrade targets).
- Java **11** language level only (no records, no `var` in lambdas is fine, no text blocks, no sealed classes, no pattern matching).
- Use `javax.*` packages everywhere (`javax.persistence`, `javax.validation`, `javax.servlet`).
- Work in steps: (1) `pom.xml` + `docker-compose.yml` + Flyway migrations, (2) domain + repositories, (3) services + web, (4) Kafka, (5) Batch, (6) security + auto-configuration, (7) tests. Run `mvn -q verify` after each step and fix failures before continuing.
- Done = `mvn verify` green (unit + integration tests with Testcontainers), app starts with `docker compose up -d && mvn spring-boot:run`, Swagger UI loads.
- Do not invent extra features. Keep each class small and readable.

---

## 1. Business domain

StockFlow manages products stored in several warehouses.

- **Product**: SKU, name, unit price (`Money`), free-form attributes (JSON: colour, size, …), active flag.
- **Warehouse**: code, name, city.
- **StockItem**: quantity of one product in one warehouse (unique product + warehouse), reorder level.
- **StockMovement**: audit row for every stock change (IN / OUT / ADJUST), with reason and reference.
- **Supplier**: name, email, lead time in days.
- **PurchaseOrder** + **PurchaseOrderLine**: buying stock from a supplier; when status becomes `RECEIVED`, stock goes **in**.
- **SalesOrder** + **SalesOrderLine**: customer order; on `CONFIRMED`, stock is reserved (goes **out**); fails with 409 if not enough stock.
- **Events**: every sales-order status change publishes an `OrderEvent` to Kafka topic `stockflow.order-events`; a listener consumes it and writes a `StockMovement` audit row when relevant.
- **Nightly batch**: job `lowStockReportJob` reads all StockItems with `quantity <= reorderLevel` (paged JPA reader), converts to report lines and writes `reports/low-stock-<date>.csv`. Triggered by `@Scheduled` cron at 02:00 and by `POST /api/admin/jobs/low-stock`.
- **Supplier price check**: `SupplierClient` calls an external HTTP endpoint (`app.supplier.base-url`) with `RestTemplate` to fetch the latest supplier price; in tests it is stubbed with `MockRestServiceServer`.

### REST API (all under `/api`, JSON)

| Method | Path | Role |
|---|---|---|
| GET | `/products` (paged), `/products/{id}` | USER |
| POST, PUT | `/products`, `/products/{id}` | ADMIN |
| GET | `/warehouses/{code}/stock` | USER |
| POST | `/stock/adjust` | ADMIN |
| POST | `/sales-orders`, GET `/sales-orders/{id}` | USER |
| POST | `/sales-orders/{id}/confirm`, `/sales-orders/{id}/cancel` | USER |
| POST | `/purchase-orders`, `/purchase-orders/{id}/receive` | ADMIN |
| POST | `/admin/jobs/low-stock` | ADMIN |

Errors: `GlobalExceptionHandler` returns `ErrorResponse { timestamp, status, code, message, path }`; 404 for not found, 409 for insufficient stock, 400 for validation errors.

---

## 2. Tech stack (pin these versions)

| Item | Version / note |
|---|---|
| Spring Boot parent | `2.7.18` |
| Java | 11 (`<java.version>11</java.version>`) |
| Build | Maven, single module |
| Web server | **Undertow** (`spring-boot-starter-undertow`, exclude Tomcat) |
| Persistence | Spring Data JPA (Hibernate 5.6, managed), PostgreSQL driver (managed), Flyway (managed) |
| JSON column | `com.vladmihalcea:hibernate-types-55:2.21.1` (`JsonBinaryType`) |
| Messaging | `spring-kafka` (managed, 2.9.x) |
| Batch | `spring-boot-starter-batch` (Spring Batch 4.3.x, managed) |
| Security | `spring-boot-starter-security` (Spring Security 5.7/5.8, managed) |
| HTTP client | `RestTemplate` + Apache HttpClient **4** (`org.apache.httpcomponents:httpclient`, managed) |
| Mapping | MapStruct `1.5.5.Final` + Lombok (managed) with `lombok-mapstruct-binding 0.2.0` |
| API docs | `org.springdoc:springdoc-openapi-ui:1.7.0` |
| Metrics | Actuator + `micrometer-registry-prometheus` |
| Tests | JUnit 5, `spring-boot-starter-test`, `spring-batch-test`, `spring-kafka-test`, Testcontainers `1.19.8` (postgresql, kafka, junit-jupiter) |

`docker-compose.yml`: `postgres:15` (db `stockflow`, user/pass `stockflow`) and a single-node Kafka in KRaft mode (`apache/kafka:3.7.0`), port 9092.

---

## 3. Package layout and class list (~50 main classes + 7 test classes)

Base package: `com.example.stockflow`

```
StockFlowApplication                         (1)

config/                                      (7)
  AppProperties              @ConfigurationProperties("app") + @ConstructorBinding, nested Supplier & Report
  SecurityConfig             extends WebSecurityConfigurerAdapter, antMatchers, httpBasic, in-memory users (user/admin)
  JacksonConfig              registers MoneyModule, WRITE_DATES_AS_TIMESTAMPS=false
  RestTemplateConfig         RestTemplate with HttpComponentsClientHttpRequestFactory (HttpClient 4)
  KafkaProducerConfig        ProducerFactory/KafkaTemplate<String, OrderEvent>, JsonSerializer
  KafkaConsumerConfig        ConsumerFactory, ConcurrentKafkaListenerContainerFactory, JsonDeserializer + trusted packages
  SchedulingConfig           @EnableScheduling

domain/                                      (12)
  BaseEntity                 @MappedSuperclass: id (@GeneratedValue(strategy = GenerationType.AUTO)), createdAt, updatedAt, @Version
  Money                      @Embeddable: BigDecimal amount, String currency
  Product                    attributes: Map<String,Object> mapped with @TypeDef(name="jsonb", typeClass=JsonBinaryType.class) + @Type(type="jsonb")
  Warehouse
  StockItem                  @ManyToOne Product, @ManyToOne Warehouse, unique constraint
  StockMovement
  MovementType               enum IN, OUT, ADJUST
  Supplier
  PurchaseOrder              @OneToMany(cascade = ALL, orphanRemoval = true) lines
  PurchaseOrderLine
  SalesOrder
  SalesOrderLine
  OrderStatus                enum DRAFT, CONFIRMED, CANCELLED, RECEIVED   (13th file, shared by both order types)

repository/                                  (7)
  ProductRepository          + JPQL search by name (LIKE, paged)
  WarehouseRepository        findByCode
  StockItemRepository        findByProductIdAndWarehouseId, @Query native "quantity <= reorder_level", @Lock(PESSIMISTIC_WRITE) finder
  StockMovementRepository
  SupplierRepository
  PurchaseOrderRepository    @EntityGraph to fetch lines
  SalesOrderRepository       @EntityGraph to fetch lines

dto/                                         (7)
  ProductRequest             javax.validation: @NotBlank sku, @NotNull @Valid price, …
  ProductResponse
  StockLevelResponse
  StockAdjustRequest
  SalesOrderRequest          + nested static class Line
  SalesOrderResponse
  ErrorResponse

mapper/                                      (2)
  ProductMapper              MapStruct, componentModel = "spring"
  OrderMapper                MapStruct for sales + purchase orders

service/                                     (5)
  ProductService
  StockService               reserve(), release(), receive(), adjust() — always writes StockMovement
  SalesOrderService          create, confirm (reserve stock, publish event), cancel (release stock, publish event)
  PurchaseOrderService       create, receive (stock in)
  SupplierClient             RestTemplate GET {base-url}/prices/{sku}; uses ResponseEntity + exchange()

web/                                         (6)
  ProductController
  StockController
  SalesOrderController
  PurchaseOrderController
  AdminJobController         launches lowStockReportJob via JobLauncher with JobParameters(date)
  GlobalExceptionHandler     @RestControllerAdvice, extends ResponseEntityExceptionHandler

web/filter/                                  (1)
  RequestIdFilter            implements javax.servlet.Filter; adds X-Request-Id header + MDC

event/                                       (3)
  OrderEvent                 plain POJO (no record): orderId, status, occurredAt, lines
  OrderEventPublisher        KafkaTemplate.send(...) and addCallback(new ListenableFutureCallback<>(){...})
  OrderEventListener         @KafkaListener(topics = "${app.kafka.order-topic}"), writes audit StockMovement

json/                                        (3)
  MoneyModule                SimpleModule registering the two classes below
  MoneySerializer            extends com.fasterxml.jackson.databind.JsonSerializer<Money>  -> {"amount":"12.50","currency":"USD"}
  MoneyDeserializer          extends com.fasterxml.jackson.databind.JsonDeserializer<Money>

batch/                                       (4)
  LowStockJobConfig          @EnableBatchProcessing; JobBuilderFactory + StepBuilderFactory; chunk(100);
                             JpaPagingItemReader<StockItem>, FlatFileItemWriter<LowStockLine>
  LowStockLine               report row POJO
  LowStockItemProcessor      ItemProcessor<StockItem, LowStockLine>
  LowStockJobScheduler       @Scheduled(cron = "${app.report.cron}") launches the job

exception/                                   (3)
  NotFoundException
  InsufficientStockException
  BusinessException

autoconfigure/                               (2)
  AuditAutoConfiguration     @Configuration + @ConditionalOnProperty("app.audit.enabled"), registered ONLY via
                             src/main/resources/META-INF/spring.factories (EnableAutoConfiguration key)
  AuditLogger                logs every StockMovement saved (simple @Component-like bean created by the auto-config)
```

Main classes: about 52. Tests (src/test/java, same package root):

```
ProductControllerTest        @WebMvcTest + @MockBean ProductService, @WithMockUser; includes a call to "/api/products/" (trailing slash) expecting 200
SalesOrderServiceTest        Mockito unit test: confirm() fails with InsufficientStockException
StockItemRepositoryIT        @DataJpaTest + Testcontainers PostgreSQL + @AutoConfigureTestDatabase(replace = NONE)
SalesOrderFlowIT             @SpringBootTest(webEnvironment = RANDOM_PORT) + TestRestTemplate + Testcontainers PostgreSQL & Kafka: create -> confirm -> event consumed -> movement saved (Awaitility)
LowStockJobIT                @SpringBatchTest + JobLauncherTestUtils, asserts CSV content
SupplierClientTest           @RestClientTest(SupplierClient.class) + MockRestServiceServer
MoneyJsonTest                @JsonTest round-trip of Money
```

---

## 4. Database (Flyway)

- `V1__init.sql`: tables for all entities, `product.attributes jsonb`, unique `(product_id, warehouse_id)` on `stock_item`, and a **single shared sequence `hibernate_sequence`** (used by `GenerationType.AUTO` under Hibernate 5).
- `V2__seed.sql`: 3 warehouses (HAN, SGN, DAD), 20 products, stock items (some below reorder level), 2 suppliers.
- `spring.jpa.hibernate.ddl-auto=validate`.

---

## 5. Configuration (`application.yml`)

Include at least:

```yaml
spring:
  datasource: { url: jdbc:postgresql://localhost:5432/stockflow, username: stockflow, password: stockflow }
  jpa: { open-in-view: false, hibernate: { ddl-auto: validate } }
  kafka:
    bootstrap-servers: localhost:9092
    consumer: { group-id: stockflow }
  batch:
    job: { enabled: false }            # do not run jobs at startup
    jdbc: { initialize-schema: always }
  mvc:
    pathmatch: { matching-strategy: ant_path_matcher }
management:
  endpoints: { web: { exposure: { include: health,info,prometheus } } }
  metrics:
    export:
      prometheus: { enabled: true }    # old property name on purpose
app:
  kafka: { order-topic: stockflow.order-events }
  supplier: { base-url: http://localhost:8089, timeout-ms: 2000 }
  report: { cron: "0 0 2 * * *", output-dir: reports }
  audit: { enabled: true }
```

---

## 6. Security

- `SecurityConfig extends WebSecurityConfigurerAdapter`, override `configure(HttpSecurity)` using `authorizeRequests().antMatchers(...)`, `httpBasic()`, CSRF disabled for `/api/**`.
- In-memory users via `configure(AuthenticationManagerBuilder)`: `user/user` (USER), `admin/admin` (USER, ADMIN), `{noop}` passwords.
- Swagger UI and `/actuator/health` are public.

---

## 7. Coding rules

- Lombok on entities/DTOs (`@Getter @Setter @NoArgsConstructor`), constructor injection in services (`@RequiredArgsConstructor`).
- Transactions on service methods only (`@Transactional`, read-only where possible).
- Money always as `BigDecimal` with scale 2.
- Log with SLF4J; include requestId from MDC in the log pattern.
- No business logic in controllers.
- README.md with: how to run, sample `curl` calls, and a section "Why this code looks old" pointing to section 9.

---

## 8. Git

- Personal GitHub account, public repo `stockflow-spring-boot-upgrade`.
- Tag the finished 2.7 baseline as `v2.7-baseline`. Each later upgrade happens on its own branch (`upgrade/3.5`, `upgrade/4.2`) with small, explained commits.

---

## 9. Intentional upgrade traps (do NOT "fix" these in the 2.7 baseline)

| # | Trap in 2.7 baseline | Breaks at | File(s) |
|---|---|---|---|
| 1 | `javax.persistence`, `javax.validation`, `javax.servlet` | 3.0 (Jakarta EE) | domain, dto, `RequestIdFilter` |
| 2 | Java 11 | 3.0 needs Java 17 | `pom.xml` |
| 3 | `WebSecurityConfigurerAdapter`, `antMatchers`, `authorizeRequests` | 3.0 / Security 6 | `SecurityConfig` |
| 4 | `@TypeDef` / `@Type(type="jsonb")` with hibernate-types-55 | 3.0 / Hibernate 6 | `Product` |
| 5 | `GenerationType.AUTO` + one shared `hibernate_sequence` | 3.0 / Hibernate 6 (per-entity sequences) | `BaseEntity`, `V1__init.sql` |
| 6 | Auto-configuration via `META-INF/spring.factories` | 3.0 (`AutoConfiguration.imports`) | `AuditAutoConfiguration` |
| 7 | `@ConstructorBinding` on the class | 3.0 (moved / mostly unnecessary) | `AppProperties` |
| 8 | Trailing-slash URL `/api/products/` works | 3.0 / Spring Framework 6 | `ProductControllerTest` |
| 9 | Apache HttpClient 4 in `RestTemplate` | 3.0 needs HttpClient 5 | `RestTemplateConfig` |
| 10 | `management.metrics.export.prometheus.enabled` | 3.0 property rename | `application.yml` |
| 11 | `KafkaTemplate.send()` + `ListenableFutureCallback` | 3.0 / Spring Kafka 3 (`CompletableFuture`) | `OrderEventPublisher` |
| 12 | `JobBuilderFactory`, `StepBuilderFactory`, `@EnableBatchProcessing` defaults | 3.0 / Spring Batch 5 | `LowStockJobConfig` |
| 13 | `ant_path_matcher` path matching | 3.x / 4.x | `application.yml` |
| 14 | Undertow | 4.0 (removed) | `pom.xml` |
| 15 | Jackson 2 `com.fasterxml.jackson.databind` serializers | 4.0 / Jackson 3 (`tools.jackson`) | `json/*` |
| 16 | `@MockBean` | removed in 4.0 (`@MockitoBean`) | `ProductControllerTest` |
| 17 | `spring-boot-starter-web` providing `RestTemplate` / classic starters | 4.0 modular starters | `pom.xml`, `RestTemplateConfig` |

Each trap becomes a short section in the upgrade write-up: symptom (error message), root cause, fix, and whether OpenRewrite fixed it automatically.
