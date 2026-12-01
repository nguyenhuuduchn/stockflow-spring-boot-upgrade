package com.example.stockflow.config;

import org.apache.hc.core5.util.Timeout;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpComponentsClientHttpRequestFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * RestClient for the supplier API, backed by Apache HttpClient 5 (RestTemplate is deprecated for removal since
 * Spring Framework 7.1, RestTemplateBuilder since Spring Boot 4.2).
 *
 * <p>The HttpClient settings are given to Boot as a {@link ClientHttpRequestFactoryBuilder} rather than set with
 * {@code RestClient.Builder.requestFactory(..)}: Boot then builds the factory, and {@code @RestClientTest} can still
 * replace it with {@code MockRestServiceServer}. The customizers run after Boot's {@code spring.http.clients.*}
 * settings, so the supplier timeouts win. StockFlow has a single RestClient, so applying them to every
 * {@code RestClient.Builder} is fine.
 */
@Configuration
public class SupplierRestClientConfig {

    @Bean
    public HttpComponentsClientHttpRequestFactoryBuilder httpComponentsRequestFactoryBuilder(AppProperties properties) {
        Timeout timeout = Timeout.ofMilliseconds(properties.getSupplier().getTimeoutMs());
        return ClientHttpRequestFactoryBuilder.httpComponents()
                .withConnectionManagerCustomizer(connectionManager -> connectionManager.setMaxConnTotal(20))
                .withConnectionConfigCustomizer(connection -> connection
                        .setConnectTimeout(timeout)
                        .setSocketTimeout(timeout))
                .withDefaultRequestConfigCustomizer(request -> request
                        .setConnectionRequestTimeout(timeout)
                        .setResponseTimeout(timeout));
    }

    @Bean
    public RestClient supplierRestClient(RestClient.Builder builder, AppProperties properties) {
        return builder
                .baseUrl(properties.getSupplier().getBaseUrl())
                .build();
    }
}
