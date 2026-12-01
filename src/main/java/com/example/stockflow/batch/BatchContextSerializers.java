package com.example.stockflow.batch;

import org.springframework.batch.core.repository.ExecutionContextSerializer;
import org.springframework.batch.core.repository.dao.JacksonExecutionContextStringSerializer;
import tools.jackson.databind.DefaultTyping;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

/**
 * ExecutionContext serializer for Spring Batch 6 that still reads the contexts written by StockFlow on Spring Boot
 * 2.7 / 3.5 (Spring Batch 4 / 5 with {@code Jackson2ExecutionContextStringSerializer}).
 *
 * <p>Batch 6 deprecates the Jackson 2 serializer, and its Jackson 3 replacement uses a different type-id layout by
 * default ({@code OBJECT_AND_NON_CONCRETE}, wrapper arrays). The old layout is "non-final types, {@code @class}
 * property", for example {@code {"@class":"java.util.HashMap","count":["java.lang.Long",412]}}; this mapper uses
 * the same settings, so old and new rows can both be read.
 */
public final class BatchContextSerializers {

    private BatchContextSerializers() {
    }

    public static ExecutionContextSerializer jackson2Compatible() {
        PolymorphicTypeValidator validator = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("java.util.")
                .allowIfSubType("java.sql.")
                .allowIfSubType("java.lang.")
                .allowIfSubType("java.math.")
                .allowIfSubType("java.time.")
                .allowIfSubType("java.net.")
                .allowIfSubType("org.springframework.batch.")
                .build();
        JsonMapper mapper = JsonMapper.builder()
                .activateDefaultTypingAsProperty(validator, DefaultTyping.NON_FINAL, "@class")
                .build();
        return new JacksonExecutionContextStringSerializer(mapper);
    }
}
