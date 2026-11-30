package com.example.stockflow.config;

import org.springframework.boot.http.client.HttpComponentsClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.autoconfigure.ClientHttpRequestFactoryBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * RestClient for the supplier API. Spring Boot builds the request factory (Apache HttpClient 5,
 * spring.http.clients.imperative.factory) with the timeouts from spring.http.clients.*; this only sizes the pool.
 * Building the factory here instead would replace the MockRestServiceServer binding in @RestClientTest.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public ClientHttpRequestFactoryBuilderCustomizer<HttpComponentsClientHttpRequestFactoryBuilder> httpClientPool() {
        return builder -> builder.withConnectionManagerCustomizer(pool -> pool.setMaxConnTotal(20));
    }

    @Bean
    public RestClient supplierRestClient(RestClient.Builder builder, AppProperties properties) {
        return builder.baseUrl(properties.getSupplier().getBaseUrl()).build();
    }
}
