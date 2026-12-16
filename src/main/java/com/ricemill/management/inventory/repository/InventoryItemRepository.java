package com.ricemill.management.inventory.repository;

import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.enums.InventoryCategory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    Optional<InventoryItem> findByIdAndActiveTrue(Long id);

    /**
     * Loads an active item under a pessimistic write lock.
     *
     * <p>Every stock movement goes through this finder so two concurrent stock-outs cannot read
     * the same stock level and both pass the "enough stock" check.</p>
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InventoryItem i where i.id = :id and i.active = true")
    Optional<InventoryItem> findByIdAndActiveTrueForUpdate(Long id);

    Optional<InventoryItem> findByItemCode(String itemCode);

    Optional<InventoryItem> findTopByItemCodeStartingWithOrderByItemCodeDesc(String prefix);

    boolean existsByItemCode(String itemCode);

    boolean existsByItemCodeAndIdNot(String itemCode, Long id);

    List<InventoryItem> findByActiveTrue();

    List<InventoryItem> findByCategoryAndActiveTrue(InventoryCategory category);

    List<InventoryItem> findByItemNameContainingIgnoreCaseAndActiveTrue(String itemName);

    /** The active item used as the milling destination for a category, if one is maintained. */
    Optional<InventoryItem> findFirstByCategoryAndActiveTrueOrderByIdAsc(InventoryCategory category);

    /** Active items of a category under a write lock, lowest id first; used by the milling posting. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select i from InventoryItem i
            where i.category = :category and i.active = true
            order by i.id asc
            """)
    List<InventoryItem> findActiveByCategoryForUpdate(@Param("category") InventoryCategory category);

    /** Items that have reached their reorder point, lowest stock first. */
    @Query("""
            select i from InventoryItem i
            where i.active = true and i.currentStock <= i.minimumStockLevel
            order by i.currentStock asc
            """)
    List<InventoryItem> findLowStockItems();
}
