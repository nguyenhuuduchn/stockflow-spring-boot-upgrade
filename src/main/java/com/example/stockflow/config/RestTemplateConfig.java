package com.example.stockflow.config;

import org.apache.http.client.HttpClient;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.HttpClientBuilder;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/** RestTemplate backed by Apache HttpClient 4 (upgrade trap #9). */
@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate supplierRestTemplate(RestTemplateBuilder builder, AppProperties properties) {
        int timeout = properties.getSupplier().getTimeoutMs();
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(timeout)
                .setConnectionRequestTimeout(timeout)
                .setSocketTimeout(timeout)
                .build();
        HttpClient httpClient = HttpClientBuilder.create()
                .setDefaultRequestConfig(requestConfig)
                .setMaxConnTotal(20)
                .build();
        return builder
                .requestFactory(() -> new HttpComponentsClientHttpRequestFactory(httpClient))
                .rootUri(properties.getSupplier().getBaseUrl())
                .build();
    }
}
