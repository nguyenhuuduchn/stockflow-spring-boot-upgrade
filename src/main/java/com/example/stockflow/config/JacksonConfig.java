package com.example.stockflow.config;

import com.example.stockflow.json.MoneyModule;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.DateTimeFeature;

@Configuration
public class JacksonConfig {

    /** Module beans are registered on Boot's auto-configured JsonMapper (Jackson 3). */
    @Bean
    public MoneyModule moneyModule() {
        return new MoneyModule();
    }

    /**
     * Keeps the JSON written by the 3.5 version:
     * <ul>
     *   <li>ISO dates (already the Jackson 3 default; kept explicit because the API contract depends on it);</li>
     *   <li>properties in declaration order: Jackson 3 sorts them alphabetically by default, and puts
     *       constructor properties first, which reorders every response ({@code ErrorResponse} would start with
     *       {@code status} instead of {@code timestamp}).</li>
     * </ul>
     */
    @Bean
    public JsonMapperBuilderCustomizer jackson2CompatibleOutput() {
        return builder -> builder
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
                .disable(MapperFeature.SORT_CREATOR_PROPERTIES_FIRST);
    }
}
