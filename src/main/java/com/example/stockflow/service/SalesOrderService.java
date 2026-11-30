package com.example.stockflow.service;

import com.example.stockflow.domain.OrderStatus;
import com.example.stockflow.domain.Product;
import com.example.stockflow.domain.SalesOrder;
import com.example.stockflow.domain.SalesOrderLine;
import com.example.stockflow.domain.Warehouse;
import com.example.stockflow.dto.SalesOrderRequest;
import com.example.stockflow.dto.SalesOrderResponse;
import com.example.stockflow.event.OrderEventPublisher;
import com.example.stockflow.exception.BusinessException;
import com.example.stockflow.exception.NotFoundException;
import com.example.stockflow.mapper.OrderMapper;
import com.example.stockflow.repository.ProductRepository;
import com.example.stockflow.repository.SalesOrderRepository;
import com.example.stockflow.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SalesOrderService {

    private final SalesOrderRepository salesOrderRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final StockService stockService;
    private final OrderMapper orderMapper;
    private final OrderEventPublisher orderEventPublisher;

    @Transactional
    public SalesOrderResponse create(SalesOrderRequest request) {
        Warehouse warehouse = warehouseRepository.findByCode(request.getWarehouseCode())
                .orElseThrow(() -> NotFoundException.of("Warehouse", request.getWarehouseCode()));
        SalesOrder order = new SalesOrder();
        order.setCustomerName(request.getCustomerName());
        order.setWarehouse(warehouse);
        for (SalesOrderRequest.Line requested : request.getLines()) {
            Product product = productRepository.findBySku(requested.getSku())
                    .orElseThrow(() -> NotFoundException.of("Product", requested.getSku()));
            SalesOrderLine line = new SalesOrderLine();
            line.setProduct(product);
            line.setQuantity(requested.getQuantity());
            line.setUnitPrice(product.getPrice());
            order.addLine(line);
        }
        return orderMapper.toResponse(salesOrderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public SalesOrderResponse get(Long id) {
        return orderMapper.toResponse(find(id));
    }

    /**
     * Reserves stock for every line and publishes an event;
     * throws InsufficientStockException (409) if any line cannot be served.
     */
    @Transactional
    public SalesOrderResponse confirm(Long id) {
        SalesOrder order = find(id);
        requireStatus(order, OrderStatus.DRAFT, "confirm");
        for (SalesOrderLine line : order.getLines()) {
            stockService.reserve(line.getProduct(), order.getWarehouse(), line.getQuantity(), reference(order));
        }
        order.setStatus(OrderStatus.CONFIRMED);
        orderEventPublisher.publish(order);
        return orderMapper.toResponse(order);
    }

    /** Cancels the order and publishes an event; stock is released only if it had been reserved. */
    @Transactional
    public SalesOrderResponse cancel(Long id) {
        SalesOrder order = find(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessException("INVALID_STATUS", "Sales order " + id + " is already cancelled");
        }
        if (order.getStatus() == OrderStatus.CONFIRMED) {
            for (SalesOrderLine line : order.getLines()) {
                stockService.release(line.getProduct(), order.getWarehouse(), line.getQuantity(), reference(order));
            }
        }
        order.setStatus(OrderStatus.CANCELLED);
        orderEventPublisher.publish(order);
        return orderMapper.toResponse(order);
    }

    private SalesOrder find(Long id) {
        return salesOrderRepository.findWithLinesById(id).orElseThrow(() -> NotFoundException.of("Sales order", id));
    }

    private static void requireStatus(SalesOrder order, OrderStatus expected, String action) {
        if (order.getStatus() != expected) {
            throw new BusinessException("INVALID_STATUS",
                    "Cannot " + action + " sales order " + order.getId() + " in status " + order.getStatus());
        }
    }

    private static String reference(SalesOrder order) {
        return "SO-" + order.getId();
    }
}
