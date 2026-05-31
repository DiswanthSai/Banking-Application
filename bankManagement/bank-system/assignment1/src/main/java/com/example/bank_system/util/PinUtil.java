package com.example.bank_system.util;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

public class PinUtil {
    public static String hashPin(String pin) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(pin.getBytes());
            return Base64.getEncoder().encodeToString(encodedHash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Error hashing PIN", e);
        }
    }

    public static boolean verifyPin(String rawPin, String hashedPin) {
        if (rawPin == null || hashedPin == null)
            return false;
        return hashPin(rawPin).equals(hashedPin);
    }
}
