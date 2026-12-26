package com.ricemill.management.security.otp;

public class OtpDeliveryNotConfiguredException extends RuntimeException {
    public OtpDeliveryNotConfiguredException(String message) {
        super(message);
    }
}
