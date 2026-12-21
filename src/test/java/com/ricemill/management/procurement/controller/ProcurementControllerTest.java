package com.ricemill.management.procurement.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.procurement.dto.request.ProcurementRequestDTO;
import com.ricemill.management.procurement.dto.response.FarmerProcurementSummaryDTO;
import com.ricemill.management.procurement.dto.response.ProcurementResponseDTO;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.service.ProcurementService;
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
 * Web slice tests for the Procurement API: HTTP status codes, request validation, the
 * {@code ApiResponse} envelope and exception mapping.
 */
@WebMvcTest(ProcurementController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "MANAGER")
class ProcurementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProcurementService procurementService;

    @Test
    void postCreatesProcurementAndReturns201() throws Exception {
        when(procurementService.createProcurement(any(ProcurementRequestDTO.class)))
                .thenReturn(response());

        mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.message").value("Procurement recorded successfully"))
                .andExpect(jsonPath("$.data.procurementCode").value("PROC-2026-0001"))
                .andExpect(jsonPath("$.data.netWeight").value(800.000))
                .andExpect(jsonPath("$.data.totalAmount").value(20400.00))
                .andExpect(jsonPath("$.data.balanceAmount").value(15400.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_PAID"));

        verify(procurementService).createProcurement(any(ProcurementRequestDTO.class));
    }

    @Test
    void getByIdReturns200() throws Exception {
        when(procurementService.getProcurementById(1L)).thenReturn(response());

        mockMvc.perform(get("/api/v1/procurements/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.farmerName").value("Ravi Kumar"))
                .andExpect(jsonPath("$.data.farmerPhoneNumber").value("9876543210"));
    }

    @Test
    void getAllReturns200() throws Exception {
        when(procurementService.getAllProcurements()).thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/procurements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(1));
    }

    @Test
    void putReturns200() throws Exception {
        when(procurementService.updateProcurement(eq(1L), any(ProcurementRequestDTO.class)))
                .thenReturn(response());

        mockMvc.perform(put("/api/v1/procurements/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Procurement updated successfully"));
    }

    @Test
    void patchDeactivateReturns200() throws Exception {
        when(procurementService.deactivateProcurement(1L)).thenReturn(response());

        mockMvc.perform(patch("/api/v1/procurements/1/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Procurement deactivated successfully"));
    }

    @Test
    void getByFarmerReturns200() throws Exception {
        when(procurementService.getProcurementsByFarmer(1L)).thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/procurements/farmer/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].farmerId").value(1));
    }

    @Test
    void searchByFarmerNameReturns200() throws Exception {
        when(procurementService.searchByFarmerName("Ravi")).thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/procurements/search").param("farmerName", "Ravi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void dateRangeReturns200() throws Exception {
        when(procurementService.getProcurementsBetweenDates(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)))
                .thenReturn(List.of(response()));

        mockMvc.perform(get("/api/v1/procurements/date-range")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void farmerSummaryReturns200() throws Exception {
        when(procurementService.getFarmerProcurementSummary(1L)).thenReturn(summary());

        mockMvc.perform(get("/api/v1/procurements/farmer/1/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.farmerId").value(1))
                .andExpect(jsonPath("$.data.totalProcurementCount").value(3))
                .andExpect(jsonPath("$.data.totalNetWeight").value(2400.000))
                .andExpect(jsonPath("$.data.totalBalanceAmount").value(35000.00));
    }

    @Test
    void invalidRequestReturns400() throws Exception {
        ProcurementRequestDTO invalid = request();
        invalid.setGrossWeight(BigDecimal.ZERO);
        invalid.setPaddyVariety("");

        mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.grossWeight").exists())
                .andExpect(jsonPath("$.errors.paddyVariety").exists());
    }

    @Test
    void missingProcurementReturns404() throws Exception {
        when(procurementService.getProcurementById(99L))
                .thenThrow(ResourceNotFoundException.of("Procurement", "id", 99L));

        mockMvc.perform(get("/api/v1/procurements/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Procurement not found with id: '99'"));
    }

    @Test
    void businessRuleViolationReturns400() throws Exception {
        when(procurementService.createProcurement(any(ProcurementRequestDTO.class)))
                .thenThrow(new IllegalArgumentException("Tare weight cannot exceed gross weight"));

        mockMvc.perform(post("/api/v1/procurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tare weight cannot exceed gross weight"));
    }

    private ProcurementRequestDTO request() {
        ProcurementRequestDTO request = new ProcurementRequestDTO();
        request.setFarmerId(1L);
        request.setProcurementDate(LocalDate.of(2026, 1, 15));
        request.setPaddyVariety("BPT 5204");
        request.setGrossWeight(new BigDecimal("1000.000"));
        request.setTareWeight(new BigDecimal("200.000"));
        request.setPricePerKg(new BigDecimal("25.50"));
        request.setPaidAmount(new BigDecimal("5000.00"));
        request.setVehicleNumber("AP 16 AB 1234");
        request.setNotes("First lot");
        return request;
    }

    private ProcurementResponseDTO response() {
        ProcurementResponseDTO response = new ProcurementResponseDTO();
        response.setId(1L);
        response.setProcurementCode("PROC-2026-0001");
        response.setFarmerId(1L);
        response.setFarmerName("Ravi Kumar");
        response.setFarmerPhoneNumber("9876543210");
        response.setProcurementDate(LocalDate.of(2026, 1, 15));
        response.setPaddyVariety("BPT 5204");
        response.setGrossWeight(new BigDecimal("1000.000"));
        response.setTareWeight(new BigDecimal("200.000"));
        response.setNetWeight(new BigDecimal("800.000"));
        response.setPricePerKg(new BigDecimal("25.50"));
        response.setTotalAmount(new BigDecimal("20400.00"));
        response.setPaidAmount(new BigDecimal("5000.00"));
        response.setBalanceAmount(new BigDecimal("15400.00"));
        response.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        response.setVehicleNumber("AP 16 AB 1234");
        response.setNotes("First lot");
        return response;
    }

    private FarmerProcurementSummaryDTO summary() {
        FarmerProcurementSummaryDTO summary = new FarmerProcurementSummaryDTO();
        summary.setFarmerId(1L);
        summary.setFarmerName("Ravi Kumar");
        summary.setTotalProcurementCount(3);
        summary.setTotalNetWeight(new BigDecimal("2400.000"));
        summary.setTotalProcurementAmount(new BigDecimal("60000.00"));
        summary.setTotalPaidAmount(new BigDecimal("25000.00"));
        summary.setTotalBalanceAmount(new BigDecimal("35000.00"));
        return summary;
    }
}
