package com.ricemill.management.dashboard.controller;

import com.ricemill.management.dashboard.dto.DashboardOverviewDTO;
import com.ricemill.management.dashboard.service.DashboardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DashboardController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser
  class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DashboardService dashboardService;

    @Test
    void validDateRange_returns200() throws Exception {
        when(dashboardService.getOverview(eq("2026-01-01"), eq("2026-01-31")))
                .thenReturn(new DashboardOverviewDTO());
        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-01-31"))
                .andExpect(status().isOk());
    }

    @Test
    void onlyStartDate_returns200() throws Exception {
        when(dashboardService.getOverview(eq("2026-01-01"), eq(null)))
                .thenReturn(new DashboardOverviewDTO());
        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .param("startDate", "2026-01-01"))
                .andExpect(status().isOk());
    }

    @Test
    void onlyEndDate_returns200() throws Exception {
        when(dashboardService.getOverview(eq(null), eq("2026-01-31")))
                .thenReturn(new DashboardOverviewDTO());
        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .param("endDate", "2026-01-31"))
                .andExpect(status().isOk());
    }

    @Test
    void invalidDateFormat_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .param("startDate", "01-01-2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void startDateAfterEndDate_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .param("startDate", "2026-02-01")
                        .param("endDate", "2026-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void inclusiveBoundary_returns200() throws Exception {
        when(dashboardService.getOverview(eq("2026-01-15"), eq("2026-01-15")))
                .thenReturn(new DashboardOverviewDTO());
        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .param("startDate", "2026-01-15")
                        .param("endDate", "2026-01-15"))
                .andExpect(status().isOk());
    }
}