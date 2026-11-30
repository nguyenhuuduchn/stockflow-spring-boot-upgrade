package com.example.stockflow.exception;

public class InsufficientStockException extends BusinessException {

    public InsufficientStockException(String sku, String warehouseCode, int requested, int available) {
        super("INSUFFICIENT_STOCK", String.format("Insufficient stock for %s in %s: requested %d, available %d",
                sku, warehouseCode, requested, available));
    }
}
