package com.ricemill.management.procurement.dto.response;

import com.ricemill.management.procurement.enums.PaymentStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Outbound representation of a procurement, including the farmer snapshot and all
 * server-calculated amounts.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProcurementResponseDTO {

    private Long id;
    private String procurementCode;
    private Long farmerId;
    private String farmerName;
    private String farmerPhoneNumber;
    private LocalDate procurementDate;
    private String paddyVariety;
    private BigDecimal grossWeight;
    private BigDecimal tareWeight;
    private BigDecimal netWeight;
    private BigDecimal pricePerKg;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal balanceAmount;
    private PaymentStatus paymentStatus;
    private String vehicleNumber;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
