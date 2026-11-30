package com.example.stockflow.service;

import com.example.stockflow.domain.Money;
import com.example.stockflow.domain.OrderStatus;
import com.example.stockflow.domain.Product;
import com.example.stockflow.domain.SalesOrder;
import com.example.stockflow.domain.SalesOrderLine;
import com.example.stockflow.domain.Warehouse;
import com.example.stockflow.event.OrderEventPublisher;
import com.example.stockflow.exception.BusinessException;
import com.example.stockflow.exception.InsufficientStockException;
import com.example.stockflow.mapper.OrderMapper;
import com.example.stockflow.repository.ProductRepository;
import com.example.stockflow.repository.SalesOrderRepository;
import com.example.stockflow.repository.WarehouseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SalesOrderServiceTest {

    @Mock
    private SalesOrderRepository salesOrderRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private StockService stockService;
    @Mock
    private OrderMapper orderMapper;
    @Mock
    private OrderEventPublisher orderEventPublisher;

    @InjectMocks
    private SalesOrderService salesOrderService;

    @Test
    void confirmFailsWithInsufficientStock() {
        SalesOrder order = draftOrder();
        given(salesOrderRepository.findWithLinesById(1L)).willReturn(Optional.of(order));
        willThrow(new InsufficientStockException("SKU-001", "HAN", 500, 3))
                .given(stockService).reserve(any(Product.class), any(Warehouse.class), anyInt(), anyString());

        assertThatThrownBy(() -> salesOrderService.confirm(1L))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("SKU-001");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.DRAFT);
        verify(orderEventPublisher, never()).publish(any());
    }

    @Test
    void confirmRejectsOrderThatIsNotDraft() {
        SalesOrder order = draftOrder();
        order.setStatus(OrderStatus.CANCELLED);
        given(salesOrderRepository.findWithLinesById(1L)).willReturn(Optional.of(order));

        assertThatThrownBy(() -> salesOrderService.confirm(1L)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(stockService, orderEventPublisher);
    }

    private static SalesOrder draftOrder() {
        Warehouse warehouse = new Warehouse();
        warehouse.setId(10L);
        warehouse.setCode("HAN");
        Product product = new Product();
        product.setId(20L);
        product.setSku("SKU-001");
        product.setPrice(Money.of("7.50", "USD"));

        SalesOrder order = new SalesOrder();
        order.setId(1L);
        order.setCustomerName("Ann");
        order.setWarehouse(warehouse);
        SalesOrderLine line = new SalesOrderLine();
        line.setProduct(product);
        line.setQuantity(500);
        line.setUnitPrice(product.getPrice());
        order.addLine(line);
        return order;
    }
}
