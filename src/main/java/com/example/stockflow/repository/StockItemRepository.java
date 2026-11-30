package com.example.stockflow.repository;

import com.example.stockflow.domain.StockItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface StockItemRepository extends JpaRepository<StockItem, Long> {

    Optional<StockItem> findByProductIdAndWarehouseId(Long productId, Long warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockItem s where s.product.id = :productId and s.warehouse.id = :warehouseId")
    Optional<StockItem> findForUpdate(@Param("productId") Long productId, @Param("warehouseId") Long warehouseId);

    @Query(value = "select * from stock_item where quantity <= reorder_level order by id", nativeQuery = true)
    List<StockItem> findBelowReorderLevel();

    @EntityGraph(attributePaths = {"product", "warehouse"})
    List<StockItem> findByWarehouseCodeOrderByProductSku(String code);
}
