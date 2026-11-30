package com.example.stockflow.config;

import com.example.stockflow.json.MoneyModule;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JacksonConfig {

    /** Module beans are registered on Boot's auto-configured ObjectMapper. */
    @Bean
    public MoneyModule moneyModule() {
        return new MoneyModule();
    }

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer dateFormatCustomizer() {
        return builder -> builder.featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
}
