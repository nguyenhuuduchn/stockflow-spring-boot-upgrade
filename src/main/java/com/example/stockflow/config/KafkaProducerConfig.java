package com.example.stockflow.config;

import com.example.stockflow.event.OrderEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.kafka.autoconfigure.KafkaConfigBuilder;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

@Configuration
public class KafkaProducerConfig {

    @Bean
    public ProducerFactory<String, OrderEvent> orderEventProducerFactory(KafkaProperties kafkaProperties,
                                                                         KafkaConnectionDetails connectionDetails,
                                                                         JsonMapper jsonMapper) {
        return new DefaultKafkaProducerFactory<>(producerConfig(kafkaProperties, connectionDetails),
                new StringSerializer(), new JacksonJsonSerializer<>(jsonMapper));
    }

    @Bean
    public KafkaTemplate<String, OrderEvent> orderEventKafkaTemplate(
            ProducerFactory<String, OrderEvent> orderEventProducerFactory) {
        return new KafkaTemplate<>(orderEventProducerFactory);
    }

    @Bean
    public NewTopic orderEventsTopic(@Value("${app.kafka.order-topic}") String topic) {
        return TopicBuilder.name(topic).partitions(1).replicas(1).build();
    }

    /** spring.kafka.* producer settings, built the way Boot's own producer factory builds them (Boot 4.2+). */
    private static Map<String, Object> producerConfig(KafkaProperties kafkaProperties,
                                                      KafkaConnectionDetails connectionDetails) {
        return KafkaConfigBuilder.of(kafkaProperties).producer().withConnectionDetails(connectionDetails).build();
    }
}
