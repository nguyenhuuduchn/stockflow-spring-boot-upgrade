package com.example.stockflow.mapper;

import com.example.stockflow.domain.PurchaseOrder;
import com.example.stockflow.domain.PurchaseOrderLine;
import com.example.stockflow.domain.SalesOrder;
import com.example.stockflow.domain.SalesOrderLine;
import com.example.stockflow.dto.PurchaseOrderResponse;
import com.example.stockflow.dto.SalesOrderResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface OrderMapper {

    @Mapping(target = "warehouseCode", source = "warehouse.code")
    SalesOrderResponse toResponse(SalesOrder order);

    @Mapping(target = "sku", source = "product.sku")
    SalesOrderResponse.Line toLine(SalesOrderLine line);

    @Mapping(target = "supplierId", source = "supplier.id")
    @Mapping(target = "supplierName", source = "supplier.name")
    @Mapping(target = "warehouseCode", source = "warehouse.code")
    PurchaseOrderResponse toResponse(PurchaseOrder order);

    @Mapping(target = "sku", source = "product.sku")
    PurchaseOrderResponse.Line toLine(PurchaseOrderLine line);
}
