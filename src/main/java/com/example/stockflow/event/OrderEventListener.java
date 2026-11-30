package com.example.stockflow.event;

import com.example.stockflow.domain.OrderStatus;
import com.example.stockflow.service.StockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consumes order events and writes an audit StockMovement for confirmed orders. */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventListener {

    private final StockService stockService;

    @KafkaListener(topics = "${app.kafka.order-topic}")
    public void onOrderEvent(OrderEvent event) {
        log.info("Received order event {}", event);
        if (event.getStatus() == OrderStatus.CONFIRMED) {
            stockService.auditOrderEvent(event.getOrderId(), event.getStatus());
        }
    }
}
