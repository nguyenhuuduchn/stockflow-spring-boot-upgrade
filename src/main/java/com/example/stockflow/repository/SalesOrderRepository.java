package com.example.stockflow.repository;

import com.example.stockflow.domain.SalesOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long> {

    @EntityGraph(attributePaths = {"lines", "lines.product", "warehouse"})
    @Query("select so from SalesOrder so where so.id = :id")
    Optional<SalesOrder> findWithLinesById(@Param("id") Long id);
}
