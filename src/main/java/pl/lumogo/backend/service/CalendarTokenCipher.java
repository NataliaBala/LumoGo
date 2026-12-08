package pl.lumogo.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Component
public class CalendarTokenCipher {

    private static final Logger LOGGER = LoggerFactory.getLogger(CalendarTokenCipher.class);
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec key;

    public CalendarTokenCipher(
        @Value("${app.calendar.encryption-key:}") String encryptionKey,
        @Value("${app.jwt.secret}") String jwtSecret
    ) {
        try {
            if (encryptionKey.isBlank()) {
                encryptionKey = jwtSecret;
                LOGGER.warn("GOOGLE_TOKEN_ENCRYPTION_KEY is not set; deriving calendar token encryption from JWT_SECRET. "
                    + "Set a dedicated stable key before production use.");
            }
            if (encryptionKey.length() < 32) {
                throw new IllegalStateException("GOOGLE_TOKEN_ENCRYPTION_KEY must contain at least 32 characters");
            }
            byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                .digest(encryptionKey.getBytes(StandardCharsets.UTF_8));
            this.key = new SecretKeySpec(keyBytes, "AES");
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to initialize calendar token encryption", ex);
        }
    }

    public String encrypt(String value) {
        byte[] nonce = new byte[NONCE_LENGTH];
        RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] result = Arrays.copyOf(nonce, nonce.length + ciphertext.length);
            System.arraycopy(ciphertext, 0, result, nonce.length, ciphertext.length);
            return Base64.getEncoder().encodeToString(result);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to encrypt calendar token", ex);
        }
    }

    public String decrypt(String value) {
        byte[] encrypted = Base64.getDecoder().decode(value);
        if (encrypted.length <= NONCE_LENGTH) {
            throw new IllegalStateException("Stored calendar token is invalid");
        }
        byte[] nonce = Arrays.copyOfRange(encrypted, 0, NONCE_LENGTH);
        byte[] ciphertext = Arrays.copyOfRange(encrypted, NONCE_LENGTH, encrypted.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to decrypt calendar token", ex);
        }
    }
}
