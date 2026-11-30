package com.example.stockflow.config;

import com.example.stockflow.event.OrderEvent;
import org.springframework.boot.kafka.autoconfigure.DefaultKafkaConsumerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spring Boot creates the ConsumerFactory and the kafkaListenerContainerFactory; this only plugs in a
 * Jackson 3 value deserializer (wrapped in ErrorHandlingDeserializer) for {@link OrderEvent}.
 */
@Configuration
public class KafkaConsumerConfig {

    @Bean
    public DefaultKafkaConsumerFactoryCustomizer orderEventValueDeserializer(JsonMapper jsonMapper) {
        return factory -> useOrderEventDeserializer(factory, jsonMapper);
    }

    /** Boot's factory is typed DefaultKafkaConsumerFactory<?, ?>; this application only consumes OrderEvents. */
    @SuppressWarnings("unchecked")
    private static void useOrderEventDeserializer(DefaultKafkaConsumerFactory<?, ?> factory, JsonMapper jsonMapper) {
        ((DefaultKafkaConsumerFactory<Object, OrderEvent>) factory).setValueDeserializerSupplier(() -> {
            JacksonJsonDeserializer<OrderEvent> json = new JacksonJsonDeserializer<>(OrderEvent.class, jsonMapper);
            json.addTrustedPackages("com.example.stockflow.event");
            return new ErrorHandlingDeserializer<>(json);
        });
    }
}
