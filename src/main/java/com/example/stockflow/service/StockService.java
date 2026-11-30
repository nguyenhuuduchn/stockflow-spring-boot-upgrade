package com.example.stockflow.service;

import com.example.stockflow.autoconfigure.AuditLogger;
import com.example.stockflow.domain.MovementType;
import com.example.stockflow.domain.OrderStatus;
import com.example.stockflow.domain.Product;
import com.example.stockflow.domain.SalesOrder;
import com.example.stockflow.domain.SalesOrderLine;
import com.example.stockflow.domain.StockItem;
import com.example.stockflow.domain.StockMovement;
import com.example.stockflow.domain.Warehouse;
import com.example.stockflow.dto.StockAdjustRequest;
import com.example.stockflow.dto.StockLevelResponse;
import com.example.stockflow.exception.InsufficientStockException;
import com.example.stockflow.exception.NotFoundException;
import com.example.stockflow.repository.ProductRepository;
import com.example.stockflow.repository.SalesOrderRepository;
import com.example.stockflow.repository.StockItemRepository;
import com.example.stockflow.repository.StockMovementRepository;
import com.example.stockflow.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/** Every stock change goes through here and always writes a {@link StockMovement}. */
@Service
@RequiredArgsConstructor
public class StockService {

    private final StockItemRepository stockItemRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final ObjectProvider<AuditLogger> auditLogger;

    @Transactional(readOnly = true)
    public List<StockLevelResponse> stockLevels(String warehouseCode) {
        warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> NotFoundException.of("Warehouse", warehouseCode));
        return stockItemRepository.findByWarehouseCodeOrderByProductSku(warehouseCode).stream()
                .map(StockService::toLevel)
                .collect(Collectors.toList());
    }

    /** Takes stock out for an order; fails if not enough is available. */
    @Transactional
    public void reserve(Product product, Warehouse warehouse, int quantity, String reference) {
        StockItem item = stockItemRepository.findForUpdate(product.getId(), warehouse.getId())
                .orElseThrow(() -> new InsufficientStockException(product.getSku(), warehouse.getCode(), quantity, 0));
        if (item.getQuantity() < quantity) {
            throw new InsufficientStockException(product.getSku(), warehouse.getCode(), quantity, item.getQuantity());
        }
        item.setQuantity(item.getQuantity() - quantity);
        record(product, warehouse, MovementType.OUT, quantity, "Sales order reserved", reference);
    }

    /** Puts previously reserved stock back. */
    @Transactional
    public void release(Product product, Warehouse warehouse, int quantity, String reference) {
        StockItem item = lockOrCreate(product, warehouse);
        item.setQuantity(item.getQuantity() + quantity);
        record(product, warehouse, MovementType.IN, quantity, "Sales order released", reference);
    }

    /** Stock coming in from a supplier. */
    @Transactional
    public void receive(Product product, Warehouse warehouse, int quantity, String reference) {
        StockItem item = lockOrCreate(product, warehouse);
        item.setQuantity(item.getQuantity() + quantity);
        record(product, warehouse, MovementType.IN, quantity, "Purchase order received", reference);
    }

    @Transactional
    public StockLevelResponse adjust(StockAdjustRequest request) {
        Product product = productRepository.findBySku(request.getSku())
                .orElseThrow(() -> NotFoundException.of("Product", request.getSku()));
        Warehouse warehouse = warehouseRepository.findByCode(request.getWarehouseCode())
                .orElseThrow(() -> NotFoundException.of("Warehouse", request.getWarehouseCode()));
        StockItem item = lockOrCreate(product, warehouse);
        int newQuantity = item.getQuantity() + request.getDelta();
        if (newQuantity < 0) {
            throw new InsufficientStockException(product.getSku(), warehouse.getCode(),
                    -request.getDelta(), item.getQuantity());
        }
        item.setQuantity(newQuantity);
        record(product, warehouse, MovementType.ADJUST, request.getDelta(), request.getReason(), "MANUAL");
        return toLevel(item);
    }


    /**
     * Writes one audit movement per order line for a consumed order event.
     * Idempotent: a redelivered event for the same order and status is ignored.
     */
    @Transactional
    public void auditOrderEvent(Long orderId, OrderStatus status) {
        String reference = "EVT-SO-" + orderId + "-" + status;
        if (!stockMovementRepository.findByReference(reference).isEmpty()) {
            return;
        }
        SalesOrder order = salesOrderRepository.findWithLinesById(orderId)
                .orElseThrow(() -> NotFoundException.of("Sales order", orderId));
        for (SalesOrderLine line : order.getLines()) {
            record(line.getProduct(), order.getWarehouse(), MovementType.OUT, line.getQuantity(),
                    "Order event " + status, reference);
        }
    }

    private StockItem lockOrCreate(Product product, Warehouse warehouse) {
        return stockItemRepository.findForUpdate(product.getId(), warehouse.getId())
                .orElseGet(() -> {
                    StockItem item = new StockItem();
                    item.setProduct(product);
                    item.setWarehouse(warehouse);
                    return stockItemRepository.save(item);
                });
    }

    private void record(Product product, Warehouse warehouse, MovementType type, int quantity,
                        String reason, String reference) {
        StockMovement movement = new StockMovement();
        movement.setProduct(product);
        movement.setWarehouse(warehouse);
        movement.setType(type);
        movement.setQuantity(quantity);
        movement.setReason(reason);
        movement.setReference(reference);
        StockMovement saved = stockMovementRepository.save(movement);
        auditLogger.ifAvailable(logger -> logger.log(saved));
    }

    private static StockLevelResponse toLevel(StockItem item) {
        StockLevelResponse level = new StockLevelResponse();
        level.setWarehouseCode(item.getWarehouse().getCode());
        level.setSku(item.getProduct().getSku());
        level.setProductName(item.getProduct().getName());
        level.setQuantity(item.getQuantity());
        level.setReorderLevel(item.getReorderLevel());
        level.setBelowReorderLevel(item.getQuantity() <= item.getReorderLevel());
        return level;
    }
}
