package com.ricemill.management.milling.dto.response;

import com.ricemill.management.milling.enums.MillingType;
import com.ricemill.management.milling.enums.OwnershipType;
import com.ricemill.management.procurement.enums.PaymentStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Outbound representation of a milling batch, including the farmer/procurement snapshot and
 * every server-calculated weight and amount.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MillingBatchResponseDTO {

    private Long id;
    private String batchCode;
    private MillingType millingType;
    private Long farmerId;
    private String farmerName;
    private String farmerPhoneNumber;
    private Long procurementId;
    private String procurementCode;
    private LocalDate millingDate;
    private String paddyVariety;
    private BigDecimal inputPaddyWeight;
    private BigDecimal headRiceWeight;
    private BigDecimal brokenRiceWeight;
    private BigDecimal branWeight;
    private BigDecimal huskWeight;
    private BigDecimal totalOutputWeight;
    private BigDecimal processingLossWeight;
    private BigDecimal millingChargePerKg;
    private BigDecimal totalMillingCharge;
    private BigDecimal paidAmount;
    private BigDecimal balanceAmount;
    private PaymentStatus paymentStatus;
    private OwnershipType ownershipType;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
