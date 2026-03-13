package com.vaultsecrets.controller;

import com.vaultsecrets.config.AppSecretsProperties;
import com.vaultsecrets.encryption.JasyptEncryptionService;
import com.vaultsecrets.env.EnvironmentSecretsService;
import com.vaultsecrets.rotation.SecretRotationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/secrets")
@RequiredArgsConstructor
@Slf4j
public class SecretsController {

    private final JasyptEncryptionService encryptionService;
    private final SecretRotationService   rotationService;
    private final EnvironmentSecretsService envService;
    private final AppSecretsProperties    secretsProperties;

    // -------------------------------------------------------------------------
    // Jasypt encryption
    // -------------------------------------------------------------------------

    @PostMapping("/encrypt")
    public ResponseEntity<Map<String, String>> encrypt(@RequestParam String value) {
        String enc = encryptionService.encrypt(value);
        return ResponseEntity.ok(Map.of(
            "input",     value,
            "encrypted", "ENC(" + enc + ")",
            "usage",     "Paste ENC(" + enc + ") into application.properties"
        ));
    }

    @PostMapping("/decrypt")
    public ResponseEntity<Map<String, String>> decrypt(@RequestParam String encrypted) {
        // Strip ENC(...) wrapper if present
        String raw = encrypted.trim();
        if (raw.startsWith("ENC(") && raw.endsWith(")")) {
            raw = raw.substring(4, raw.length() - 1);
        }
        String dec = encryptionService.decrypt(raw);
        return ResponseEntity.ok(Map.of("decrypted", dec));
    }

    @GetMapping("/encrypt/roundtrip")
    public ResponseEntity<Map<String, Object>> roundTrip(@RequestParam(defaultValue = "my-secret-value") String value) {
        boolean ok = encryptionService.testRoundTrip(value);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("value",   value);
        m.put("success", ok);
        return ResponseEntity.ok(m);
    }

    // -------------------------------------------------------------------------
    // Secret rotation
    // -------------------------------------------------------------------------

    @GetMapping("/rotation/status")
    public ResponseEntity<Map<String, Object>> rotationStatus() {
        return ResponseEntity.ok(rotationService.getSecretStatus());
    }

    @PostMapping("/rotation/rotate")
    public ResponseEntity<Map<String, Object>> rotate() {
        return ResponseEntity.ok(rotationService.rotateNow());
    }

    // -------------------------------------------------------------------------
    // Environment / property source abstraction
    // -------------------------------------------------------------------------

    @GetMapping("/env/info")
    public ResponseEntity<Map<String, Object>> envInfo() {
        return ResponseEntity.ok(envService.getEnvironmentInfo());
    }

    @GetMapping("/env/priority")
    public ResponseEntity<Map<String, Object>> propertySourcePriority() {
        return ResponseEntity.ok(envService.getPropertySourcePriority());
    }

    @GetMapping("/env/lookup")
    public ResponseEntity<Map<String, Object>> lookup(@RequestParam String key) {
        return ResponseEntity.ok(envService.secretLookupDemo(key));
    }

    // -------------------------------------------------------------------------
    // ConfigurationProperties demo
    // -------------------------------------------------------------------------

    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> configPropertiesDemo() {
        // Return ONLY non-sensitive info — show structure, mask secrets
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dbUrl",          secretsProperties.getDatabase().getUrl());
        m.put("dbUser",         secretsProperties.getDatabase().getUsername());
        m.put("dbPasswordMask", "****");
        m.put("jwtExpMs",       secretsProperties.getJwt().getExpirationMs());
        m.put("jwtSecretMask",  "****");
        m.put("explanation",
              "@ConfigurationProperties binds structured secrets from any PropertySource. " +
              "When Vault is enabled, these values come from Vault kv at startup and refresh with /actuator/refresh.");
        return ResponseEntity.ok(m);
    }

    // -------------------------------------------------------------------------
    // Vault concepts reference
    // -------------------------------------------------------------------------

    @GetMapping("/vault/concepts")
    public ResponseEntity<Map<String, Object>> vaultConcepts() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kv_secrets", "Key-Value secrets engine: vault kv put secret/myapp db_password=secret123");
        m.put("dynamic_secrets", "Database secrets engine: Vault generates a short-lived DB user on demand");
        m.put("leases", "Each dynamic secret has a TTL (e.g., 1h). Renew or rotate before expiry.");
        m.put("authentication", "Token / AppRole / Kubernetes / AWS IAM — AppRole recommended for apps");
        m.put("spring_config", "spring.cloud.vault.enabled=true + spring.cloud.vault.uri=http://vault:8200");
        m.put("spring_refresh", "POST /actuator/refresh to pull updated Vault secrets without restart");
        m.put("best_practices", Map.of(
            "never_log_secrets",      "Use masked logging, never log full secret values",
            "short_ttl",              "Use short-lived dynamic secrets rather than long-lived static ones",
            "least_privilege",        "Each app/service gets a Vault policy scoped to only its secrets",
            "rotate_on_compromise",   "Vault can revoke all leases for a secret immediately",
            "env_var_for_password",   "Set JASYPT_ENCRYPTOR_PASSWORD / Vault token via env var, never in code"
        ));
        return ResponseEntity.ok(m);
    }
}
