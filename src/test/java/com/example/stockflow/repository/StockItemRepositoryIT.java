package com.example.stockflow.repository;

import com.example.stockflow.domain.Product;
import com.example.stockflow.domain.StockItem;
import com.example.stockflow.domain.Warehouse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class StockItemRepositoryIT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private WarehouseRepository warehouseRepository;

    @Test
    void findsItemsAtOrBelowReorderLevelWithNativeQuery() {
        List<StockItem> low = stockItemRepository.findBelowReorderLevel();

        assertThat(low).hasSize(9);
        assertThat(low).allSatisfy(item -> assertThat(item.getQuantity()).isLessThanOrEqualTo(item.getReorderLevel()));
    }

    @Test
    void findsByProductAndWarehouseAndLocksForUpdate() {
        Product product = productRepository.findBySku("SKU-004").orElseThrow(IllegalStateException::new);
        Warehouse han = warehouseRepository.findByCode("HAN").orElseThrow(IllegalStateException::new);

        Optional<StockItem> plain = stockItemRepository.findByProductIdAndWarehouseId(product.getId(), han.getId());
        Optional<StockItem> locked = stockItemRepository.findForUpdate(product.getId(), han.getId());

        assertThat(plain).isPresent();
        assertThat(plain.get().getQuantity()).isEqualTo(3);
        assertThat(locked).containsSame(plain.get());
    }

    @Test
    void readsJsonbAttributes() {
        Product product = productRepository.findBySku("SKU-001").orElseThrow(IllegalStateException::new);

        assertThat(product.getAttributes()).containsEntry("colour", "green").containsEntry("size", "M");
        assertThat(product.getPrice().getAmount()).isEqualByComparingTo("7.50");
    }

    @Test
    void rejectsDuplicateProductAndWarehouse() {
        Product product = productRepository.findBySku("SKU-001").orElseThrow(IllegalStateException::new);
        Warehouse han = warehouseRepository.findByCode("HAN").orElseThrow(IllegalStateException::new);
        StockItem duplicate = new StockItem();
        duplicate.setProduct(product);
        duplicate.setWarehouse(han);

        assertThatThrownBy(() -> stockItemRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
