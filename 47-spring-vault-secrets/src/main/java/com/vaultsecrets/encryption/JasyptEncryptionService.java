package com.vaultsecrets.encryption;

import lombok.extern.slf4j.Slf4j;
import org.jasypt.encryption.StringEncryptor;
import org.springframework.stereotype.Service;

/**
 * Demonstrates Jasypt property encryption.
 *
 * <p>In production:
 * <ol>
 *   <li>Encrypt a secret: {@code ENC(encryptedValue)} in application.properties</li>
 *   <li>Set the master password via env var {@code JASYPT_ENCRYPTOR_PASSWORD}</li>
 *   <li>Spring Boot auto-decrypts on startup via jasypt-spring-boot-starter</li>
 * </ol>
 * </p>
 */
@Service
@Slf4j
public class JasyptEncryptionService {

    private final StringEncryptor encryptor;

    public JasyptEncryptionService(StringEncryptor encryptor) {
        this.encryptor = encryptor;
    }

    /**
     * Encrypt a plain-text value — use the output as {@code ENC(...)} in properties.
     */
    public String encrypt(String plainText) {
        String encrypted = encryptor.encrypt(plainText);
        log.info("Encrypted value (use in properties as ENC({}))", encrypted);
        return encrypted;
    }

    /**
     * Decrypt a previously encrypted value.
     */
    public String decrypt(String encryptedText) {
        return encryptor.decrypt(encryptedText);
    }

    /**
     * Encrypts, immediately decrypts, and validates round-trip correctness.
     */
    public boolean testRoundTrip(String plainText) {
        String enc  = encrypt(plainText);
        String dec  = decrypt(enc);
        boolean ok  = plainText.equals(dec);
        log.info("Round-trip test '{}' -> ENC({}) -> '{}' : {}", plainText, enc, dec, ok ? "PASS" : "FAIL");
        return ok;
    }
}
