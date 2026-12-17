package com.ricemill.management.sales.repository;

import com.ricemill.management.sales.entity.SalesOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SalesOrderItemRepository extends JpaRepository<SalesOrderItem, Long> {

    List<SalesOrderItem> findBySalesOrderId(Long salesOrderId);

    @Query("SELECT soi FROM SalesOrderItem soi WHERE soi.inventoryItem.id = :inventoryItemId")
    List<SalesOrderItem> findByInventoryItemId(@Param("inventoryItemId") Long inventoryItemId);

    @Query("SELECT soi FROM SalesOrderItem soi WHERE soi.quantity > 0 AND soi.unitPrice > 0")
    List<SalesOrderItem> findPositiveItems();

    Optional<SalesOrderItem> findTopByOrderByIdDesc();
}