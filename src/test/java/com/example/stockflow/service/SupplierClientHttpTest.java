package com.example.stockflow.service;

import com.example.stockflow.config.AppProperties;
import com.example.stockflow.config.JacksonConfig;
import com.example.stockflow.config.SupplierRestClientConfig;
import com.example.stockflow.domain.Money;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.autoconfigure.HttpClientAutoConfiguration;
import org.springframework.boot.http.client.autoconfigure.imperative.ImperativeHttpClientAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.ResourceAccessException;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * SupplierClient over real HTTP, with Boot's RestClient wiring (MockRestServiceServer in SupplierClientTest would
 * hide the request factory). Checks that the HttpClient 5 settings of SupplierRestClientConfig are really used:
 * without them RestClient has no read timeout and the slow call would hang for 3 seconds.
 */
@SpringBootTest(classes = {SupplierClient.class, SupplierRestClientConfig.class, JacksonConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "app.supplier.timeout-ms=300")
@EnableConfigurationProperties(AppProperties.class)
@ImportAutoConfiguration({JacksonAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class,
        HttpClientAutoConfiguration.class, ImperativeHttpClientAutoConfiguration.class,
        RestClientAutoConfiguration.class})
class SupplierClientHttpTest {

    private static final HttpServer SUPPLIER = startSupplier();

    @DynamicPropertySource
    static void supplierUrl(DynamicPropertyRegistry registry) {
        registry.add("app.supplier.base-url", () -> "http://localhost:" + SUPPLIER.getAddress().getPort());
    }

    @AfterAll
    static void stopSupplier() {
        SUPPLIER.stop(0);
    }

    @Autowired
    private SupplierClient supplierClient;

    @Test
    void readsPriceOverHttp() {
        assertThat(supplierClient.latestPrice("SKU-001")).isEqualTo(Money.of("6.40", "USD"));
    }

    @Test
    void appliesTheSupplierTimeout() {
        long start = System.nanoTime();

        assertThatThrownBy(() -> supplierClient.latestPrice("SLOW")).isInstanceOf(ResourceAccessException.class);

        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(2_000);
    }

    private static HttpServer startSupplier() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/prices/SKU-001", exchange -> respond(exchange,
                    "{\"amount\":\"6.4\",\"currency\":\"USD\"}"));
            server.createContext("/prices/SLOW", exchange -> {
                sleep(3_000);
                respond(exchange, "{\"amount\":\"1\",\"currency\":\"USD\"}");
            });
            server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
