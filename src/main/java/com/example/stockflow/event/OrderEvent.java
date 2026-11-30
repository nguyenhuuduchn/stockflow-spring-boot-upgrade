package com.example.stockflow.event;

import com.example.stockflow.domain.OrderStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Published on every sales-order status change. Plain POJO on purpose (no record). */
@Getter
@Setter
@NoArgsConstructor
@ToString
public class OrderEvent {

    private Long orderId;
    private OrderStatus status;
    private Instant occurredAt;
    private List<Line> lines = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    @ToString
    public static class Line {

        private String sku;
        private int quantity;

        public Line(String sku, int quantity) {
            this.sku = sku;
            this.quantity = quantity;
        }
    }
}
