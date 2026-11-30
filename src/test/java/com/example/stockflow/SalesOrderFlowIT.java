package com.example.stockflow;

import com.example.stockflow.domain.OrderStatus;
import com.example.stockflow.domain.StockMovement;
import com.example.stockflow.dto.ErrorResponse;
import com.example.stockflow.dto.SalesOrderRequest;
import com.example.stockflow.dto.SalesOrderResponse;
import com.example.stockflow.dto.StockLevelResponse;
import com.example.stockflow.repository.StockMovementRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** create -> confirm -> Kafka event consumed -> audit StockMovement saved. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.report.output-dir=target/test-reports")
@AutoConfigureRestTestClient
@Testcontainers
class SalesOrderFlowIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15");

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.7.0");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private StockMovementRepository stockMovementRepository;

    @Test
    void confirmedOrderReservesStockAndIsAuditedThroughKafka() {
        int before = stockOf("SKU-003");

        SalesOrderResponse created = post("/api/sales-orders", order("SKU-003", 4))
                .expectStatus().isCreated()
                .expectBody(SalesOrderResponse.class).returnResult().getResponseBody();
        assertThat(created.getStatus()).isEqualTo(OrderStatus.DRAFT);
        assertThat(created.getLines().get(0).getUnitPrice().getAmount()).isEqualByComparingTo("12.50");

        SalesOrderResponse confirmed = post("/api/sales-orders/" + created.getId() + "/confirm", null)
                .expectStatus().isOk()
                .expectBody(SalesOrderResponse.class).returnResult().getResponseBody();
        assertThat(confirmed.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(stockOf("SKU-003")).isEqualTo(before - 4);

        String eventReference = "EVT-SO-" + created.getId() + "-CONFIRMED";
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            List<StockMovement> audit = stockMovementRepository.findByReference(eventReference);
            assertThat(audit).hasSize(1);
            assertThat(audit.get(0).getQuantity()).isEqualTo(4);
        });
        assertThat(stockMovementRepository.findByReference("SO-" + created.getId())).hasSize(1);
    }

    @Test
    void confirmWithoutEnoughStockReturns409() {
        SalesOrderResponse created = post("/api/sales-orders", order("SKU-004", 1000))
                .expectStatus().isCreated()
                .expectBody(SalesOrderResponse.class).returnResult().getResponseBody();

        ErrorResponse error = post("/api/sales-orders/" + created.getId() + "/confirm", null)
                .expectStatus().isEqualTo(409)
                .expectBody(ErrorResponse.class).returnResult().getResponseBody();

        assertThat(error.getCode()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(get("/api/sales-orders/" + created.getId())
                .expectBody(SalesOrderResponse.class).returnResult().getResponseBody()
                .getStatus()).isEqualTo(OrderStatus.DRAFT);
    }

    private RestTestClient.ResponseSpec post(String uri, Object body) {
        RestTestClient.RequestBodySpec request = restTestClient.post().uri(uri)
                .headers(headers -> headers.setBasicAuth("user", "user"));
        return body == null ? request.exchange() : request.body(body).exchange();
    }

    private RestTestClient.ResponseSpec get(String uri) {
        return restTestClient.get().uri(uri)
                .headers(headers -> headers.setBasicAuth("user", "user"))
                .exchange();
    }

    private int stockOf(String sku) {
        StockLevelResponse[] levels = get("/api/warehouses/HAN/stock")
                .expectBody(StockLevelResponse[].class).returnResult().getResponseBody();
        return Arrays.stream(levels).filter(l -> l.getSku().equals(sku)).findFirst()
                .orElseThrow(IllegalStateException::new).getQuantity();
    }

    private static SalesOrderRequest order(String sku, int quantity) {
        SalesOrderRequest.Line line = new SalesOrderRequest.Line();
        line.setSku(sku);
        line.setQuantity(quantity);
        SalesOrderRequest request = new SalesOrderRequest();
        request.setCustomerName("Integration Test");
        request.setWarehouseCode("HAN");
        request.setLines(Collections.singletonList(line));
        return request;
    }
}
