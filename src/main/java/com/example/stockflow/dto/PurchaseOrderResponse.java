package com.example.stockflow.dto;

import com.example.stockflow.domain.Money;
import com.example.stockflow.domain.OrderStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class PurchaseOrderResponse {

    private Long id;
    private Long supplierId;
    private String supplierName;
    private String warehouseCode;
    private OrderStatus status;
    private Instant createdAt;
    private List<Line> lines;

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Line {

        private String sku;
        private int quantity;
        private Money unitPrice;
    }
}
