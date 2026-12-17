package com.ricemill.management.sales.mapper;

import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.entity.SalesOrderItem;
import com.ricemill.management.sales.dto.request.SalesOrderItemRequestDTO;
import com.ricemill.management.sales.dto.response.SalesOrderItemResponseDTO;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

@Component
public class SalesOrderItemMapper {

    private final ModelMapper modelMapper;

    @Autowired
    public SalesOrderItemMapper(ModelMapper modelMapper) {
        this.modelMapper = modelMapper;
    }

    public SalesOrderItem toEntity(SalesOrderItemRequestDTO request, SalesOrder order) {
        SalesOrderItem item = modelMapper.map(request, SalesOrderItem.class);
        item.setSalesOrder(order);
        item.setInventoryItem(null); // Will be set by service; not trusted from client
        return item;
    }

    public SalesOrderItemResponseDTO toResponse(SalesOrderItem item) {
        SalesOrderItemResponseDTO dto = new SalesOrderItemResponseDTO();
        dto.setId(item.getId());
        dto.setInventoryItemId(item.getInventoryItem().getId());
        dto.setInventoryItemName(item.getInventoryItem().getItemName());
        dto.setItemCode(item.getInventoryItem().getItemCode());
        dto.setQuantity(item.getQuantity());
        dto.setUnitPrice(item.getUnitPrice());
        dto.setDiscountAmount(item.getDiscountAmount());
        dto.setTaxAmount(item.getTaxAmount());
        dto.setLineTotal(item.getLineTotal());
        dto.setCreatedAt(item.getCreatedAt());
        dto.setUpdatedAt(item.getUpdatedAt());
        return dto;
    }
}