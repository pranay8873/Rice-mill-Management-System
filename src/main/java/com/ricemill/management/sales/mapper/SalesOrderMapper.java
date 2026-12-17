package com.ricemill.management.sales.mapper;

import com.ricemill.management.inventory.entity.InventoryItem;
import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.entity.SalesOrderItem;
import com.ricemill.management.sales.dto.request.SalesOrderRequestDTO;
import com.ricemill.management.sales.dto.request.SalesOrderItemRequestDTO;
import com.ricemill.management.sales.dto.response.SalesOrderResponseDTO;
import com.ricemill.management.sales.dto.response.SalesOrderItemResponseDTO;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class SalesOrderMapper {

    private final ModelMapper modelMapper;

    @Autowired
    public SalesOrderMapper(ModelMapper modelMapper) {
        this.modelMapper = modelMapper;
    }

    public SalesOrderResponseDTO toResponse(SalesOrder order) {
        SalesOrderResponseDTO dto = new SalesOrderResponseDTO();

        // Map customer details
        if (order.getCustomer() != null) {
            dto.setCustomerId(order.getCustomer().getId());
            dto.setCustomerName(order.getCustomer().getCustomerName());
            dto.setCustomerType(order.getCustomer().getCustomerType());
        }

        dto.setId(order.getId());
        dto.setOrderNumber(order.getOrderNumber());
        dto.setOrderDate(order.getOrderDate());
        dto.setDeliveryDate(order.getDeliveryDate());
        dto.setOrderStatus(order.getOrderStatus());
        dto.setPaymentStatus(order.getPaymentStatus());
        dto.setSubtotal(order.getSubtotal());
        dto.setDiscountAmount(order.getDiscountAmount());
        dto.setTaxAmount(order.getTaxAmount());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setPaidAmount(order.getPaidAmount());
        dto.setOutstandingAmount(order.getOutstandingAmount());
        dto.setStockDeducted(order.getStockDeducted());
        dto.setNotes(order.getNotes());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setUpdatedAt(order.getUpdatedAt());

        // Map items
        if (order.getItems() != null && !order.getItems().isEmpty()) {
            dto.setItems(order.getItems().stream()
                    .map(this::toItemResponse)
                    .collect(Collectors.toList()));
        }

        return dto;
    }

    public SalesOrderItemResponseDTO toItemResponse(SalesOrderItem item) {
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

    public SalesOrder toEntity(SalesOrderRequestDTO request) {
        SalesOrder order = new SalesOrder();
        // Set basic fields - orderNumber and timestamps will be set by entity lifecycle
        // Customer will be set by the service layer
        return order;
    }

    public void mapItemRequestToEntity(SalesOrderItemRequestDTO request, SalesOrderItem entity) {
        // Entity fields are set directly by the service
    }
}