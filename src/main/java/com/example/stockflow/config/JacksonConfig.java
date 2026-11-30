package com.example.stockflow.config;

import com.example.stockflow.json.MoneyModule;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.DateTimeFeature;

@Configuration
public class JacksonConfig {

    /** JacksonModule beans are registered on Boot's auto-configured JsonMapper (Jackson 3). */
    @Bean
    public MoneyModule moneyModule() {
        return new MoneyModule();
    }

    /**
     * Keeps the JSON wire format of the Jackson 2 versions: ISO dates (already Jackson 3's default, kept explicit)
     * and properties in declaration order (Jackson 3 sorts them alphabetically by default).
     */
    @Bean
    public JsonMapperBuilderCustomizer jsonFormatCustomizer() {
        return builder -> builder
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY);
    }
}
