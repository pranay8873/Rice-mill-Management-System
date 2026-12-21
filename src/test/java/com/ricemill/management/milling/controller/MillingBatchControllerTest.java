package com.ricemill.management.milling.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.milling.dto.request.MillingBatchRequestDTO;
import com.ricemill.management.milling.dto.response.FarmerMillingSummaryDTO;
import com.ricemill.management.milling.dto.response.MillingBatchResponseDTO;
import com.ricemill.management.milling.enums.MillingType;
import com.ricemill.management.milling.enums.OwnershipType;
import com.ricemill.management.milling.service.MillingBatchService;
import com.ricemill.management.procurement.enums.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web slice tests for the Milling API: HTTP status codes, request validation, the
 * {@code ApiResponse} envelope and exception mapping.
 */
@WebMvcTest(MillingBatchController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "MANAGER")
class MillingBatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private MillingBatchService millingBatchService;

    @Test
    void postCreatesBatchAndReturns201() throws Exception {
        when(millingBatchService.createMillingBatch(any(MillingBatchRequestDTO.class)))
                .thenReturn(response());

        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.message").value("Milling batch recorded successfully"))
                .andExpect(jsonPath("$.data.batchCode").value("MILL-2026-0001"))
                .andExpect(jsonPath("$.data.millingType").value("DIRECT_PROCUREMENT"))
                .andExpect(jsonPath("$.data.ownershipType").value("MILL_OWNED"))
                .andExpect(jsonPath("$.data.totalOutputWeight").value(950.000))
                .andExpect(jsonPath("$.data.processingLossWeight").value(50.000))
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_PAID"));

        verify(millingBatchService).createMillingBatch(any(MillingBatchRequestDTO.class));
    }

    @Test
    void getByIdReturns200() throws Exception {
        when(millingBatchService.getMillingBatchById(1L)).thenReturn(response());

        mockMvc.perform(get("/api/v1/milling-batches/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.farmerName").value("Ravi Kumar"))
                .andExpect(jsonPath("$.data.farmerPhoneNumber").value("9876543210"))
                .andExpect(jsonPath("$.data.procurementCode").value("PROC-2026-0001"));
    }

    @Test
    void getAllReturns200() throws Exception {
        when(millingBatchService.getAllMillingBatches()).thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/milling-batches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(1));
    }

    @Test
    void putReturns200() throws Exception {
        when(millingBatchService.updateMillingBatch(eq(1L), any(MillingBatchRequestDTO.class)))
                .thenReturn(response());

        mockMvc.perform(put("/api/v1/milling-batches/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Milling batch updated successfully"));
    }

    @Test
    void patchDeactivateReturns200() throws Exception {
        when(millingBatchService.deactivateMillingBatch(1L)).thenReturn(response());

        mockMvc.perform(patch("/api/v1/milling-batches/1/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Milling batch deactivated successfully"));
    }

    @Test
    void getByFarmerReturns200() throws Exception {
        when(millingBatchService.getMillingBatchesByFarmer(1L)).thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/milling-batches/farmer/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].farmerId").value(1));
    }

    @Test
    void getByProcurementReturns200() throws Exception {
        when(millingBatchService.getMillingBatchesByProcurement(10L)).thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/milling-batches/procurement/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].procurementId").value(10));
    }

    @Test
    void dateRangeReturns200() throws Exception {
        when(millingBatchService.getMillingBatchesBetweenDates(
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)))
                .thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/milling-batches/date-range")
                        .param("startDate", "2026-02-01")
                        .param("endDate", "2026-02-28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void searchByFarmerNameReturns200() throws Exception {
        when(millingBatchService.searchByFarmerName("Ravi")).thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/milling-batches/search").param("farmerName", "Ravi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void farmerSummaryReturns200() throws Exception {
        when(millingBatchService.getFarmerMillingSummary(1L)).thenReturn(summary());

        mockMvc.perform(get("/api/v1/milling-batches/farmer/1/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.farmerId").value(1))
                .andExpect(jsonPath("$.data.totalBatchCount").value(2))
                .andExpect(jsonPath("$.data.totalInputPaddyWeight").value(2000.000))
                .andExpect(jsonPath("$.data.totalBalanceAmount").value(2500.00));
    }

    @Test
    void invalidRequestReturns400() throws Exception {
        MillingBatchRequestDTO invalid = request();
        invalid.setInputPaddyWeight(BigDecimal.ZERO);
        invalid.setPaddyVariety("");
        invalid.setMillingType(null);

        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.inputPaddyWeight").exists())
                .andExpect(jsonPath("$.errors.paddyVariety").exists())
                .andExpect(jsonPath("$.errors.millingType").exists());
    }

    @Test
    void missingBatchReturns404() throws Exception {
        when(millingBatchService.getMillingBatchById(99L))
                .thenThrow(ResourceNotFoundException.of("MillingBatch", "id", 99L));

        mockMvc.perform(get("/api/v1/milling-batches/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("MillingBatch not found with id: '99'"));
    }

    @Test
    void overProcessingReturns400() throws Exception {
        when(millingBatchService.createMillingBatch(any(MillingBatchRequestDTO.class)))
                .thenThrow(new IllegalArgumentException(
                        "Input paddy weight (1500.000) exceeds remaining procurement weight (400.000)"));

        mockMvc.perform(post("/api/v1/milling-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Input paddy weight (1500.000) exceeds remaining procurement weight (400.000)"));
    }

    private MillingBatchRequestDTO request() {
        MillingBatchRequestDTO request = new MillingBatchRequestDTO();
        request.setFarmerId(1L);
        request.setProcurementId(10L);
        request.setMillingType(MillingType.DIRECT_PROCUREMENT);
        request.setMillingDate(LocalDate.of(2026, 2, 10));
        request.setPaddyVariety("BPT 5204");
        request.setInputPaddyWeight(new BigDecimal("1000.000"));
        request.setHeadRiceWeight(new BigDecimal("600.000"));
        request.setBrokenRiceWeight(new BigDecimal("150.000"));
        request.setBranWeight(new BigDecimal("100.000"));
        request.setHuskWeight(new BigDecimal("100.000"));
        request.setMillingChargePerKg(new BigDecimal("2.00"));
        request.setPaidAmount(new BigDecimal("500.00"));
        request.setNotes("Morning shift");
        return request;
    }

    private MillingBatchResponseDTO response() {
        MillingBatchResponseDTO response = new MillingBatchResponseDTO();
        response.setId(1L);
        response.setBatchCode("MILL-2026-0001");
        response.setMillingType(MillingType.DIRECT_PROCUREMENT);
        response.setFarmerId(1L);
        response.setFarmerName("Ravi Kumar");
        response.setFarmerPhoneNumber("9876543210");
        response.setProcurementId(10L);
        response.setProcurementCode("PROC-2026-0001");
        response.setMillingDate(LocalDate.of(2026, 2, 10));
        response.setPaddyVariety("BPT 5204");
        response.setInputPaddyWeight(new BigDecimal("1000.000"));
        response.setHeadRiceWeight(new BigDecimal("600.000"));
        response.setBrokenRiceWeight(new BigDecimal("150.000"));
        response.setBranWeight(new BigDecimal("100.000"));
        response.setHuskWeight(new BigDecimal("100.000"));
        response.setTotalOutputWeight(new BigDecimal("950.000"));
        response.setProcessingLossWeight(new BigDecimal("50.000"));
        response.setMillingChargePerKg(new BigDecimal("2.00"));
        response.setTotalMillingCharge(new BigDecimal("2000.00"));
        response.setPaidAmount(new BigDecimal("500.00"));
        response.setBalanceAmount(new BigDecimal("1500.00"));
        response.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        response.setOwnershipType(OwnershipType.MILL_OWNED);
        response.setNotes("Morning shift");
        return response;
    }

    private FarmerMillingSummaryDTO summary() {
        FarmerMillingSummaryDTO summary = new FarmerMillingSummaryDTO();
        summary.setFarmerId(1L);
        summary.setFarmerName("Ravi Kumar");
        summary.setTotalBatchCount(2);
        summary.setTotalInputPaddyWeight(new BigDecimal("2000.000"));
        summary.setTotalOutputWeight(new BigDecimal("1800.000"));
        summary.setTotalMillingCharge(new BigDecimal("4000.00"));
        summary.setTotalPaidAmount(new BigDecimal("1500.00"));
        summary.setTotalBalanceAmount(new BigDecimal("2500.00"));
        return summary;
    }
}
