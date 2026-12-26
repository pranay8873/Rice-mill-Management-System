package com.ricemill.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ricemill.management.farmer.entity.Farmer;
import com.ricemill.management.farmer.repository.FarmerRepository;
import com.ricemill.management.procurement.entity.Procurement;
import com.ricemill.management.procurement.enums.PaymentStatus;
import com.ricemill.management.procurement.repository.ProcurementRepository;
import com.ricemill.management.security.entity.FarmerOtp;
import com.ricemill.management.security.otp.OtpDeliveryService;
import com.ricemill.management.security.repository.FarmerOtpRepository;
import com.ricemill.management.security.service.LoginRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FarmerPortalAndOtpIntegrationTest {

    @TestConfiguration
    static class TestOtpConfig {
        @Bean
        @Primary
        InMemoryTestOtpDeliveryService testOtpDeliveryService() {
            return new InMemoryTestOtpDeliveryService();
        }
    }

    static class InMemoryTestOtpDeliveryService implements OtpDeliveryService {
        final Map<String, String> lastOtpByPhone = new ConcurrentHashMap<>();
        boolean configured = true;

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public void sendOtp(String phoneNumber, String otpCode, int expiryMinutes) {
            lastOtpByPhone.put(phoneNumber, otpCode);
        }

        void reset() {
            lastOtpByPhone.clear();
            configured = true;
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmerOtpRepository farmerOtpRepository;

    @Autowired
    private ProcurementRepository procurementRepository;

    @Autowired
    private InMemoryTestOtpDeliveryService testOtpService;

    @Autowired
    private LoginRateLimiter rateLimiter;

    private Farmer farmerA;
    private Farmer farmerB;
    private Farmer inactiveFarmer;

    @BeforeEach
    void setup() {
        testOtpService.reset();

        farmerA = createFarmer("FRM700001", "Farmer Alpha", "9876570001", true);
        farmerB = createFarmer("FRM700002", "Farmer Beta", "9876570002", true);
        inactiveFarmer = createFarmer("FRM700003", "Inactive Farmer", "9876570003", false);

        Procurement procA = new Procurement();
        procA.setProcurementCode("PRC700001");
        procA.setFarmer(farmerA);
        procA.setProcurementDate(LocalDate.now());
        procA.setPaddyVariety("Sona Masoori");
        procA.setGrossWeight(new BigDecimal("1050.000"));
        procA.setTareWeight(new BigDecimal("50.000"));
        procA.setNetWeight(new BigDecimal("1000.000"));
        procA.setPricePerKg(new BigDecimal("22.00"));
        procA.setTotalAmount(new BigDecimal("22000.00"));
        procA.setPaidAmount(new BigDecimal("12000.00"));
        procA.setBalanceAmount(new BigDecimal("10000.00"));
        procA.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        procA.setActive(true);
        procurementRepository.saveAndFlush(procA);

        Procurement procB = new Procurement();
        procB.setProcurementCode("PRC700002");
        procB.setFarmer(farmerB);
        procB.setProcurementDate(LocalDate.now());
        procB.setPaddyVariety("BPT");
        procB.setGrossWeight(new BigDecimal("520.000"));
        procB.setTareWeight(new BigDecimal("20.000"));
        procB.setNetWeight(new BigDecimal("500.000"));
        procB.setPricePerKg(new BigDecimal("20.00"));
        procB.setTotalAmount(new BigDecimal("10000.00"));
        procB.setPaidAmount(new BigDecimal("10000.00"));
        procB.setBalanceAmount(BigDecimal.ZERO);
        procB.setPaymentStatus(PaymentStatus.PAID);
        procB.setActive(true);
        procurementRepository.saveAndFlush(procB);

        // Clear rate limiter buckets between tests for deterministic execution
        for (String phone : new String[]{"9876570001", "9876570002", "9876570003", "9876570099"}) {
            rateLimiter.recordSuccess("farmer-otp-req-phone:" + phone);
            rateLimiter.recordSuccess("farmer-otp-ver-phone:" + phone);
        }
        rateLimiter.recordSuccess("farmer-otp-req-ip:127.0.0.1");
        rateLimiter.recordSuccess("farmer-otp-ver-ip:127.0.0.1");
    }

    private Farmer createFarmer(String code, String name, String phone, boolean active) {
        Farmer f = new Farmer();
        f.setFarmerCode(code);
        f.setFullName(name);
        f.setPhoneNumber(phone);
        f.setActive(active);
        return farmerRepository.saveAndFlush(f);
    }

    private void requestOtp(String phone) throws Exception {
        mockMvc.perform(post("/api/v1/auth/farmer/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"" + phone + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.otp").doesNotExist());
    }

    private String verifyOtpAndGetToken(String phone, String otp) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/farmer/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"" + phone + "\",\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.path("data").asText();
    }

    @Test
    void unconfiguredSmsProviderReturns503Honestly() throws Exception {
        testOtpService.configured = false;
        mockMvc.perform(post("/api/v1/auth/farmer/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"" + farmerA.getPhoneNumber() + "\"}"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void unknownAndInactiveFarmersDoNotReceiveOtpOrLogin() throws Exception {
        requestOtp("9876570099");
        assertNull(testOtpService.lastOtpByPhone.get("9876570099"));

        requestOtp(inactiveFarmer.getPhoneNumber());
        assertNull(testOtpService.lastOtpByPhone.get(inactiveFarmer.getPhoneNumber()));

        mockMvc.perform(post("/api/v1/auth/farmer/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"" + inactiveFarmer.getPhoneNumber() + "\",\"otp\":\"123456\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void otpAuthEnforcesOwnershipBlocksStaffEndpointsAndPreventsReuse() throws Exception {
        requestOtp(farmerA.getPhoneNumber());
        String otp = testOtpService.lastOtpByPhone.get(farmerA.getPhoneNumber());
        assertNotNull(otp);
        assertEquals(6, otp.length());

        // OTP stored hashed, never plaintext
        FarmerOtp stored = farmerOtpRepository
                .findTopByPhoneNumberAndUsedAtIsNullAndInvalidatedAtIsNullOrderByCreatedAtDesc(farmerA.getPhoneNumber())
                .orElseThrow();
        assertNotEquals(otp, stored.getOtpHash());

        // Resend within cooldown rejected with 429
        mockMvc.perform(post("/api/v1/auth/farmer/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"" + farmerA.getPhoneNumber() + "\"}"))
                .andExpect(status().isTooManyRequests());

        // Authenticate farmer A
        String tokenA = verifyOtpAndGetToken(farmerA.getPhoneNumber(), otp);
        assertFalse(tokenA.isBlank());

        // Replay / reuse of same OTP rejected
        mockMvc.perform(post("/api/v1/auth/farmer/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"" + farmerA.getPhoneNumber() + "\",\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isUnauthorized());

        // Farmer A sees ONLY Farmer A's profile and procurements (never Farmer B)
        mockMvc.perform(get("/api/v1/farmer-portal/profile")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.farmerCode").value("FRM700001"));

        mockMvc.perform(get("/api/v1/farmer-portal/procurements")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].procurementCode").value("PRC700001"));

        // Farmer A CANNOT access any staff, admin, dashboard, or other farmer API
        mockMvc.perform(get("/api/v1/farmers/" + farmerB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/farmers")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/farmers/" + inactiveFarmer.getId() + "/activate")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/procurements/farmer/" + farmerB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
    }

    @Test
    void expiredAndInvalidOtpRejected() throws Exception {
        requestOtp(farmerB.getPhoneNumber());
        String otp = testOtpService.lastOtpByPhone.get(farmerB.getPhoneNumber());
        String wrong = otp.equals("000000") ? "111111" : "000000";

        mockMvc.perform(post("/api/v1/auth/farmer/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"" + farmerB.getPhoneNumber() + "\",\"otp\":\"" + wrong + "\"}"))
                .andExpect(status().isUnauthorized());

        // Expire OTP in DB and verify rejection
        FarmerOtp stored = farmerOtpRepository
                .findTopByPhoneNumberAndUsedAtIsNullAndInvalidatedAtIsNullOrderByCreatedAtDesc(farmerB.getPhoneNumber())
                .orElseThrow();
        stored.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        farmerOtpRepository.saveAndFlush(stored);

        mockMvc.perform(post("/api/v1/auth/farmer/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"" + farmerB.getPhoneNumber() + "\",\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isUnauthorized());
    }
}
