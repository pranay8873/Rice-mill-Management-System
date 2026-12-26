package com.ricemill.management.security.otp;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Configurable HTTP/REST SMS OTP delivery implementation using Java 21's built-in {@link HttpClient}.
 *
 * <p>Requires explicit environment configuration; never simulates delivery in production:
 * <ul>
 *   <li>{@code OTP_SMS_ENABLED=true}</li>
 *   <li>{@code OTP_SMS_PROVIDER_URL} — SMS gateway endpoint accepting JSON POST</li>
 *   <li>{@code OTP_SMS_API_KEY} — bearer API key</li>
 *   <li>{@code OTP_SMS_SENDER_ID} — optional sender header/ID</li>
 * </ul>
 */
@Slf4j
@Service
public class HttpOtpDeliveryService implements OtpDeliveryService {

    private final boolean enabled;
    private final String providerUrl;
    private final String apiKey;
    private final String senderId;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public HttpOtpDeliveryService(
            @Value("${app.otp.sms.enabled:false}") boolean enabled,
            @Value("${app.otp.sms.provider-url:}") String providerUrl,
            @Value("${app.otp.sms.api-key:}") String apiKey,
            @Value("${app.otp.sms.sender-id:RICEMILL}") String senderId,
            ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.providerUrl = providerUrl == null ? "" : providerUrl.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.senderId = senderId == null ? "RICEMILL" : senderId.trim();
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    @Override
    public boolean isConfigured() {
        return enabled && !providerUrl.isBlank() && !apiKey.isBlank();
    }

    @Override
    public void sendOtp(String phoneNumber, String otpCode, int expiryMinutes) {
        if (!isConfigured()) {
            throw new OtpDeliveryNotConfiguredException(
                    "SMS OTP delivery is not configured on this server. Set OTP_SMS_ENABLED, OTP_SMS_PROVIDER_URL, and OTP_SMS_API_KEY."
            );
        }

        try {
            String message = "Your RiceMill ERP login OTP is " + otpCode
                    + ". It expires in " + expiryMinutes + " minutes. Do not share this code.";
            String jsonBody = objectMapper.writeValueAsString(Map.of(
                    "to", phoneNumber,
                    "senderId", senderId,
                    "message", message
            ));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(providerUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.error("SMS provider rejected OTP dispatch with HTTP status {}", response.statusCode());
                throw new OtpDeliveryException("Unable to send OTP via SMS provider.");
            }
        } catch (OtpDeliveryException | OtpDeliveryNotConfiguredException ex) {
            throw ex;
        } catch (Exception ex) {
            // Never log OTP or API key
            log.error("Failed to dispatch OTP via configured SMS provider: {}", ex.getClass().getSimpleName());
            throw new OtpDeliveryException("Unable to send OTP via SMS provider.");
        }
    }

    public static class OtpDeliveryException extends RuntimeException {
        public OtpDeliveryException(String message) {
            super(message);
        }
    }
}
