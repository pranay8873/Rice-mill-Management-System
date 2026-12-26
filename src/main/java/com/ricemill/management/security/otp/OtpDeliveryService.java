package com.ricemill.management.security.otp;

/**
 * Provider-independent abstraction for delivering one-time passwords (OTPs) to farmers.
 * Implementations must never log or expose plaintext OTP values.
 */
public interface OtpDeliveryService {

    /** Returns true only when real provider credentials are configured and delivery is enabled. */
    boolean isConfigured();

    /**
     * Dispatches the OTP to the given Indian mobile number.
     *
     * @throws OtpDeliveryNotConfiguredException if no SMS provider is configured
     * @throws OtpDeliveryException if the provider rejects or fails delivery
     */
    void sendOtp(String phoneNumber, String otpCode, int expiryMinutes);
}
