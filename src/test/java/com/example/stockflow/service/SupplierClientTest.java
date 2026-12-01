package com.example.stockflow.service;

import com.example.stockflow.config.AppProperties;
import com.example.stockflow.config.JacksonConfig;
import com.example.stockflow.config.SupplierRestClientConfig;
import com.example.stockflow.domain.Money;
import com.example.stockflow.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@RestClientTest(SupplierClient.class)
@Import({SupplierRestClientConfig.class, JacksonConfig.class})
@EnableConfigurationProperties(AppProperties.class)
@TestPropertySource(properties = "app.supplier.base-url=http://supplier.test")
class SupplierClientTest {

    @Autowired
    private SupplierClient supplierClient;

    @Autowired
    private MockRestServiceServer server;

    @Test
    void fetchesLatestPrice() {
        server.expect(requestTo("http://supplier.test/prices/SKU-001"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"amount\":\"6.4\",\"currency\":\"USD\"}", MediaType.APPLICATION_JSON));

        Money price = supplierClient.latestPrice("SKU-001");

        assertThat(price).isEqualTo(Money.of("6.40", "USD"));
        server.verify();
    }

    @Test
    void unknownSkuBecomesNotFound() {
        server.expect(requestTo("http://supplier.test/prices/NOPE"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> supplierClient.latestPrice("NOPE")).isInstanceOf(NotFoundException.class);
    }
}
