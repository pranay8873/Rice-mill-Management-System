package com.ricemill.management.inventory.service;

import com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO;
import com.ricemill.management.inventory.dto.request.StockAdjustmentRequestDTO;
import com.ricemill.management.inventory.dto.request.StockOperationRequestDTO;
import com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO;
import com.ricemill.management.inventory.dto.response.InventoryTransactionResponseDTO;
import com.ricemill.management.inventory.dto.response.StockUpdateResponseDTO;
import com.ricemill.management.inventory.enums.InventoryCategory;

import java.util.List;

/**
 * Business operations for inventory items, their stock levels and their movement history.
 */
public interface InventoryService {

    InventoryItemResponseDTO createInventoryItem(InventoryItemRequestDTO request);

    List<InventoryItemResponseDTO> getAllInventoryItems();

    InventoryItemResponseDTO getInventoryItemById(Long id);

    InventoryItemResponseDTO updateInventoryItem(Long id, InventoryItemRequestDTO request);

    InventoryItemResponseDTO deactivateInventoryItem(Long id);

    StockUpdateResponseDTO addStock(Long itemId, StockOperationRequestDTO request);

    StockUpdateResponseDTO reduceStock(Long itemId, StockOperationRequestDTO request);

    StockUpdateResponseDTO adjustStock(Long itemId, StockAdjustmentRequestDTO request);

    InventoryItemResponseDTO getCurrentStock(Long itemId);

    List<InventoryItemResponseDTO> getLowStockItems();

    List<InventoryItemResponseDTO> searchItemsByName(String itemName);

    List<InventoryItemResponseDTO> getItemsByCategory(InventoryCategory category);

    List<InventoryTransactionResponseDTO> getTransactionsByItemId(Long itemId);
}
