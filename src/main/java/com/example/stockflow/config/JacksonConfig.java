package com.example.stockflow.config;

import com.example.stockflow.json.MoneyModule;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.cfg.DateTimeFeature;

@Configuration
public class JacksonConfig {

    /** JacksonModule beans are registered on Boot's auto-configured JsonMapper (Jackson 3). */
    @Bean
    public MoneyModule moneyModule() {
        return new MoneyModule();
    }

    /** Already Jackson 3's default; kept explicit because the JSON contract depends on it. */
    @Bean
    public JsonMapperBuilderCustomizer dateFormatCustomizer() {
        return builder -> builder.disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
}
