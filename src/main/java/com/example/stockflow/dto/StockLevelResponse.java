package com.example.stockflow.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class StockLevelResponse {

    private String warehouseCode;
    private String sku;
    private String productName;
    private int quantity;
    private int reorderLevel;
    private boolean belowReorderLevel;
}
