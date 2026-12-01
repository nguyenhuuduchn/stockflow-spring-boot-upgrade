package com.example.stockflow.config;

import com.example.stockflow.event.OrderEvent;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.boot.kafka.autoconfigure.KafkaConfigBuilder;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

@Configuration
public class KafkaConsumerConfig {

    @Bean
    public ConsumerFactory<String, OrderEvent> orderEventConsumerFactory(KafkaProperties kafkaProperties,
                                                                         KafkaConnectionDetails connectionDetails,
                                                                         JsonMapper jsonMapper) {
        JacksonJsonDeserializer<OrderEvent> json = new JacksonJsonDeserializer<>(OrderEvent.class, jsonMapper);
        json.addTrustedPackages("com.example.stockflow.event");
        return new DefaultKafkaConsumerFactory<>(consumerConfig(kafkaProperties, connectionDetails),
                new StringDeserializer(), new ErrorHandlingDeserializer<>(json));
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, OrderEvent> kafkaListenerContainerFactory(
            ConsumerFactory<String, OrderEvent> orderEventConsumerFactory) {
        ConcurrentKafkaListenerContainerFactory<String, OrderEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(orderEventConsumerFactory);
        return factory;
    }

    /** spring.kafka.* consumer settings, built the way Boot's own consumer factory builds them (Boot 4.2+). */
    private static Map<String, Object> consumerConfig(KafkaProperties kafkaProperties,
                                                      KafkaConnectionDetails connectionDetails) {
        return KafkaConfigBuilder.of(kafkaProperties).consumer().withConnectionDetails(connectionDetails).build();
    }
}
