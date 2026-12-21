package com.ricemill.management.farmer.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.common.exception.ResourceNotFoundException;
import com.ricemill.management.farmer.dto.request.FarmerRequestDTO;
import com.ricemill.management.farmer.dto.response.FarmerResponseDTO;
import com.ricemill.management.farmer.service.FarmerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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
 * Web slice tests for the Farmer API: they verify HTTP status codes, request validation, the
 * {@code ApiResponse} envelope and exception mapping without starting a database.
 */
@WebMvcTest(FarmerController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "MANAGER")
class FarmerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FarmerService farmerService;

    @Test
    void postCreatesFarmerAndReturns201() throws Exception {
        when(farmerService.registerFarmer(any(FarmerRequestDTO.class))).thenReturn(response(1L, true));

        mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.message").value("Farmer registered successfully"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.farmerCode").value("FRM000001"))
                .andExpect(jsonPath("$.data.fullName").value("Ravi Kumar"))
                .andExpect(jsonPath("$.data.phoneNumber").value("9876543210"));

        verify(farmerService).registerFarmer(any(FarmerRequestDTO.class));
    }

    @Test
    void getByIdReturns200() throws Exception {
        when(farmerService.getFarmerById(1L)).thenReturn(response(1L, true));

        mockMvc.perform(get("/api/v1/farmers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.message").value("Farmer retrieved successfully"))
                .andExpect(jsonPath("$.data.fullName").value("Ravi Kumar"));
    }

    @Test
    void getAllReturns200WithList() throws Exception {
        when(farmerService.getAllFarmers()).thenReturn(List.of(response(1L, true), response(2L, true)));

        mockMvc.perform(get("/api/v1/farmers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(1));
    }

    @Test
    void putReturns200WithUpdatedFarmer() throws Exception {
        when(farmerService.updateFarmer(eq(1L), any(FarmerRequestDTO.class)))
                .thenReturn(response(1L, true));

        mockMvc.perform(put("/api/v1/farmers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Farmer updated successfully"))
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    void patchDeactivateReturns200() throws Exception {
        when(farmerService.deactivateFarmer(1L)).thenReturn(response(1L, false));

        mockMvc.perform(patch("/api/v1/farmers/1/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Farmer deactivated successfully"))
                .andExpect(jsonPath("$.data.active").value(false));
    }

    @Test
    void searchReturns200WithMatches() throws Exception {
        when(farmerService.searchFarmersByName("Ravi")).thenReturn(List.of(response(1L, true)));

        mockMvc.perform(get("/api/v1/farmers/search").param("name", "Ravi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].fullName").value("Ravi Kumar"));
    }

    @Test
    void activeFarmersReturns200() throws Exception {
        when(farmerService.getActiveFarmers()).thenReturn(List.of(response(1L, true)));

        mockMvc.perform(get("/api/v1/farmers/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void invalidRequestReturns400WithFieldErrors() throws Exception {
        FarmerRequestDTO invalid = request();
        invalid.setFullName("");
        invalid.setPhoneNumber("12345");

        mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed for one or more fields"))
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.phoneNumber").exists())
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void missingFarmerReturns404() throws Exception {
        when(farmerService.getFarmerById(99L))
                .thenThrow(ResourceNotFoundException.of("Farmer", "id", 99L));

        mockMvc.perform(get("/api/v1/farmers/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Farmer not found with id: '99'"));
    }

    @Test
    void duplicatePhoneNumberReturns409() throws Exception {
        when(farmerService.registerFarmer(any(FarmerRequestDTO.class)))
                .thenThrow(new com.ricemill.management.common.exception.DuplicatePhoneNumberException("9876543210"));

        mockMvc.perform(post("/api/v1/farmers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    private FarmerRequestDTO request() {
        FarmerRequestDTO request = new FarmerRequestDTO();
        request.setFullName("Ravi Kumar");
        request.setPhoneNumber("9876543210");
        request.setVillage("Kothapalli");
        request.setDistrict("Rajanna Sircilla");
        request.setState("Telangana");
        request.setPinCode("505301");
        return request;
    }

    private FarmerResponseDTO response(Long id, boolean active) {
        FarmerResponseDTO response = new FarmerResponseDTO();
        response.setId(id);
        response.setFarmerCode("FRM000001");
        response.setFullName("Ravi Kumar");
        response.setPhoneNumber("9876543210");
        response.setVillage("Kothapalli");
        response.setDistrict("Rajanna Sircilla");
        response.setState("Telangana");
        response.setPinCode("505301");
        response.setActive(active);
        return response;
    }
}
