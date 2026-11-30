package com.example.stockflow.service;

import com.example.stockflow.domain.OrderStatus;
import com.example.stockflow.domain.Product;
import com.example.stockflow.domain.PurchaseOrder;
import com.example.stockflow.domain.PurchaseOrderLine;
import com.example.stockflow.domain.Supplier;
import com.example.stockflow.domain.Warehouse;
import com.example.stockflow.dto.PurchaseOrderRequest;
import com.example.stockflow.dto.PurchaseOrderResponse;
import com.example.stockflow.exception.BusinessException;
import com.example.stockflow.exception.NotFoundException;
import com.example.stockflow.mapper.OrderMapper;
import com.example.stockflow.repository.ProductRepository;
import com.example.stockflow.repository.PurchaseOrderRepository;
import com.example.stockflow.repository.SupplierRepository;
import com.example.stockflow.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PurchaseOrderService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierRepository supplierRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final StockService stockService;
    private final OrderMapper orderMapper;

    @Transactional
    public PurchaseOrderResponse create(PurchaseOrderRequest request) {
        Supplier supplier = supplierRepository.findById(request.getSupplierId())
                .orElseThrow(() -> NotFoundException.of("Supplier", request.getSupplierId()));
        Warehouse warehouse = warehouseRepository.findByCode(request.getWarehouseCode())
                .orElseThrow(() -> NotFoundException.of("Warehouse", request.getWarehouseCode()));
        PurchaseOrder order = new PurchaseOrder();
        order.setSupplier(supplier);
        order.setWarehouse(warehouse);
        for (PurchaseOrderRequest.Line requested : request.getLines()) {
            Product product = productRepository.findBySku(requested.getSku())
                    .orElseThrow(() -> NotFoundException.of("Product", requested.getSku()));
            PurchaseOrderLine line = new PurchaseOrderLine();
            line.setProduct(product);
            line.setQuantity(requested.getQuantity());
            line.setUnitPrice(requested.getUnitPrice());
            order.addLine(line);
        }
        return orderMapper.toResponse(purchaseOrderRepository.save(order));
    }

    /** Marks the order RECEIVED and puts every line into stock. */
    @Transactional
    public PurchaseOrderResponse receive(Long id) {
        PurchaseOrder order = purchaseOrderRepository.findWithLinesById(id)
                .orElseThrow(() -> NotFoundException.of("Purchase order", id));
        if (order.getStatus() != OrderStatus.DRAFT) {
            throw new BusinessException("INVALID_STATUS",
                    "Cannot receive purchase order " + id + " in status " + order.getStatus());
        }
        for (PurchaseOrderLine line : order.getLines()) {
            stockService.receive(line.getProduct(), order.getWarehouse(), line.getQuantity(), "PO-" + order.getId());
        }
        order.setStatus(OrderStatus.RECEIVED);
        return orderMapper.toResponse(order);
    }
}
