package com.ricemill.management.inventory.repository;

import com.ricemill.management.inventory.entity.InventoryTransaction;
import com.ricemill.management.inventory.enums.ReferenceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InventoryTransactionRepository extends JpaRepository<InventoryTransaction, Long> {

    List<InventoryTransaction> findByInventoryItemIdOrderByTransactionDateDescIdDesc(Long itemId);

    List<InventoryTransaction> findByReferenceTypeAndReferenceIdOrderByIdAsc(
            ReferenceType referenceType, Long referenceId);

    boolean existsByReferenceTypeAndReferenceId(ReferenceType referenceType, Long referenceId);

    boolean existsByReferenceTypeAndReferenceIdAndInventoryItemId(
            ReferenceType referenceType, Long referenceId, Long inventoryItemId);
}
