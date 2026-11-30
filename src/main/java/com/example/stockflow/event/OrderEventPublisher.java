package com.example.stockflow.event;

import com.example.stockflow.domain.SalesOrder;
import com.example.stockflow.domain.SalesOrderLine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.concurrent.ListenableFutureCallback;

import java.time.Instant;

/** Sends {@link OrderEvent}s; uses ListenableFutureCallback on purpose (upgrade trap #11). */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventPublisher {

    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;

    @Value("${app.kafka.order-topic}")
    private String topic;

    /** Publishes after the surrounding transaction commits (or immediately if there is none). */
    public void publish(SalesOrder order) {
        OrderEvent event = toEvent(order);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(event);
                }
            });
        } else {
            send(event);
        }
    }

    private void send(OrderEvent event) {
        kafkaTemplate.send(topic, String.valueOf(event.getOrderId()), event)
                .addCallback(new ListenableFutureCallback<SendResult<String, OrderEvent>>() {
                    @Override
                    public void onSuccess(SendResult<String, OrderEvent> result) {
                        log.info("Published {} for order {} at offset {}", event.getStatus(), event.getOrderId(),
                                result.getRecordMetadata().offset());
                    }

                    @Override
                    public void onFailure(Throwable ex) {
                        log.error("Failed to publish {} for order {}", event.getStatus(), event.getOrderId(), ex);
                    }
                });
    }

    private static OrderEvent toEvent(SalesOrder order) {
        OrderEvent event = new OrderEvent();
        event.setOrderId(order.getId());
        event.setStatus(order.getStatus());
        event.setOccurredAt(Instant.now());
        for (SalesOrderLine line : order.getLines()) {
            event.getLines().add(new OrderEvent.Line(line.getProduct().getSku(), line.getQuantity()));
        }
        return event;
    }
}
