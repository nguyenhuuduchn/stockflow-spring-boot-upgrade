package com.example.stockflow.json;

import com.example.stockflow.config.JacksonConfig;
import com.example.stockflow.domain.Money;
import com.example.stockflow.dto.ErrorResponse;
import com.example.stockflow.dto.ProductResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

/** Jackson 3 (Spring Boot 4) must write responses exactly like Jackson 2 did on the 3.5 version. */
@JsonTest
@Import(JacksonConfig.class)
class ResponseJsonFormatTest {

    @Autowired
    private JacksonTester<ProductResponse> productJson;

    @Autowired
    private JacksonTester<ErrorResponse> errorJson;

    @Test
    void keepsDeclarationOrderInsteadOfJackson3AlphabeticalOrder() throws Exception {
        ProductResponse product = new ProductResponse();
        product.setId(1L);
        product.setSku("SKU-001");
        product.setName("Product 1");
        product.setPrice(Money.of("7.5", "USD"));
        product.setAttributes(Collections.singletonMap("colour", "green"));
        product.setActive(true);

        assertThat(productJson.write(product).getJson()).isEqualTo("{\"id\":1,\"sku\":\"SKU-001\",\"name\":\"Product 1\","
                + "\"price\":{\"amount\":\"7.50\",\"currency\":\"USD\"},\"attributes\":{\"colour\":\"green\"},\"active\":true}");
    }

    @Test
    void writesTimestampFirstAndAsIsoString() throws Exception {
        ErrorResponse error = new ErrorResponse(404, "NOT_FOUND", "Product not found: 99", "/api/products/99");
        error.setTimestamp(Instant.parse("2026-01-15T10:15:30Z"));

        assertThat(errorJson.write(error).getJson()).isEqualTo("{\"timestamp\":\"2026-01-15T10:15:30Z\",\"status\":404,"
                + "\"code\":\"NOT_FOUND\",\"message\":\"Product not found: 99\",\"path\":\"/api/products/99\"}");
    }
}
