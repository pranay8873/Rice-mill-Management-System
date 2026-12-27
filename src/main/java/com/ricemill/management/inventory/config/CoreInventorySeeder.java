package com.ricemill.management.inventory.config;

import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.inventory.repository.InventoryItemRepository;
import com.ricemill.management.milling.enums.OwnershipType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.List;

/**
 * Ensures the inventory items required to post milling output exist on startup.
 *
 * <p>Strictly idempotent: an item is created only when no active item exists for
 * the category. Existing items are never modified, reactivated, overwritten or
 * deleted, so existing stock balances and transactions are always preserved.</p>
 */
@Slf4j
@Configuration
@ConditionalOnProperty(
        name = "app.inventory.seed-core-items",
        havingValue = "true",
        matchIfMissing = true
)
public class CoreInventorySeeder {

    public record CoreInventorySeed(String name, InventoryCategory category) {}

    public static final List<CoreInventorySeed> CORE_ITEMS = List.of(
            new CoreInventorySeed("Head Rice", InventoryCategory.HEAD_RICE),
            new CoreInventorySeed("Broken Rice", InventoryCategory.BROKEN_RICE),
            new CoreInventorySeed("Rice Bran", InventoryCategory.RICE_BRAN),
            new CoreInventorySeed("Rice Husk", InventoryCategory.RICE_HUSK)
    );

    @Bean
    public CommandLineRunner seedCoreInventoryItems(InventoryItemRepository inventoryItemRepository) {
        return args -> {
            int created = seedMissingCoreItems(inventoryItemRepository);
            if (created > 0) {
                log.info("Seeded {} missing core inventory item(s).", created);
            }
        };
    }

    /**
     * Inserts only missing core items by category. Never updates or deletes any
     * existing inventory item row.
     */
    public static int seedMissingCoreItems(InventoryItemRepository inventoryItemRepository) {
        int created = 0;
        for (CoreInventorySeed seed : CORE_ITEMS) {
            if (inventoryItemRepository.findFirstByCategoryAndActiveTrueOrderByIdAsc(seed.category()).isPresent()) {
                continue;
            }

            InventoryItem item = new InventoryItem();
            item.setItemCode(nextItemCode(inventoryItemRepository));
            item.setItemName(seed.name());
            item.setCategory(seed.category());
            item.setUnitOfMeasurement(UnitOfMeasurement.KG);
            item.setCurrentStock(BigDecimal.ZERO);
            item.setMinimumStockLevel(BigDecimal.ZERO);
            item.setMaximumStockLevel(new BigDecimal("100000.000"));
            item.setUnitCost(BigDecimal.ZERO);
            item.setOwnershipType(OwnershipType.MILL_OWNED);
            item.setActive(true);

            inventoryItemRepository.save(item);
            created++;
        }
        return created;
    }

    private static String nextItemCode(InventoryItemRepository inventoryItemRepository) {
        String prefix = "ITM";
        long sequence = inventoryItemRepository
                .findTopByItemCodeStartingWithOrderByItemCodeDesc(prefix)
                .map(item -> parseSequence(item.getItemCode(), prefix) + 1)
                .orElse(1L);

        String candidate = "%s%06d".formatted(prefix, sequence);
        while (inventoryItemRepository.existsByItemCode(candidate)) {
            sequence++;
            candidate = "%s%06d".formatted(prefix, sequence);
        }
        return candidate;
    }

    private static long parseSequence(String itemCode, String prefix) {
        try {
            return Long.parseLong(itemCode.substring(prefix.length()));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}