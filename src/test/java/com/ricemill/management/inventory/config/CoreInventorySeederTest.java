package com.ricemill.management.inventory.config;

import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.milling.enums.OwnershipType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class CoreInventorySeederTest {

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private InventoryItemRepository repository;

    @BeforeEach
    void cleanTestTables() {
        repository.deleteAll();
    }

    @Test
    void missingCoreItems_shouldBeSeededAndIdempotent() {
        int created = CoreInventorySeeder.seedMissingCoreItems(repository);
        assertEquals(4, created);

        for (InventoryCategory cat : java.util.List.of(
                InventoryCategory.HEAD_RICE,
                InventoryCategory.BROKEN_RICE,
                InventoryCategory.RICE_BRAN,
                InventoryCategory.RICE_HUSK)) {
            var item = repository.findFirstByCategoryAndActiveTrueOrderByIdAsc(cat)
                    .orElseThrow(() -> new AssertionError("No active item for " + cat));
            assertNotNull(item.getItemCode());
            assertEquals(cat, item.getCategory());
            assertEquals(UnitOfMeasurement.KG, item.getUnitOfMeasurement());
            assertEquals(0, BigDecimal.ZERO.compareTo(item.getCurrentStock()));
        }

        int createdAgain = CoreInventorySeeder.seedMissingCoreItems(repository);
        assertEquals(0, createdAgain);

        assertEquals(1, repository.findByCategoryAndActiveTrue(InventoryCategory.HEAD_RICE).size());
        assertEquals(1, repository.findByCategoryAndActiveTrue(InventoryCategory.BROKEN_RICE).size());
        assertEquals(1, repository.findByCategoryAndActiveTrue(InventoryCategory.RICE_BRAN).size());
        assertEquals(1, repository.findByCategoryAndActiveTrue(InventoryCategory.RICE_HUSK).size());
    }

    @Test
    void alreadyActiveItems_shouldNotBeOverwritten() {
        InventoryItem existing = new InventoryItem();
        existing.setItemCode("ITM999999");
        existing.setItemName("Existing Head Rice");
        existing.setCategory(InventoryCategory.HEAD_RICE);
        existing.setUnitOfMeasurement(UnitOfMeasurement.KG);
        existing.setCurrentStock(BigDecimal.ZERO);
        existing.setMinimumStockLevel(BigDecimal.ZERO);
        existing.setMaximumStockLevel(new BigDecimal("100000.000"));
        existing.setUnitCost(BigDecimal.ZERO);
        existing.setOwnershipType(OwnershipType.MILL_OWNED);
        existing.setActive(true);
        repository.save(existing);

        int created = CoreInventorySeeder.seedMissingCoreItems(repository);
        assertEquals(3, created, "Only the other three categories should be seeded");

        var item = repository.findFirstByCategoryAndActiveTrueOrderByIdAsc(InventoryCategory.HEAD_RICE).orElseThrow();
        assertEquals("Existing Head Rice", item.getItemName());
    }
}