package com.example.stockflow.batch;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One row of the low-stock CSV report. */
@Getter
@Setter
@NoArgsConstructor
public class LowStockLine {

    public static final String[] FIELDS =
            {"warehouseCode", "sku", "productName", "quantity", "reorderLevel", "shortfall"};

    private String warehouseCode;
    private String sku;
    private String productName;
    private int quantity;
    private int reorderLevel;
    private int shortfall;
}
