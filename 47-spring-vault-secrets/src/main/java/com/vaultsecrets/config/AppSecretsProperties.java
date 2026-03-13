package com.vaultsecrets.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Demonstrates @ConfigurationProperties for structured secrets management.
 *
 * <p>In production, bind these from HashiCorp Vault, AWS Secrets Manager,
 * or encrypted property files. Here they default to safe placeholder values
 * so tests can run without any external dependency.</p>
 */
@ConfigurationProperties(prefix = "app.secrets")
@Data
public class AppSecretsProperties {

    /** Database connection secret (normally from Vault kv/secret). */
    private Database database = new Database();

    /** External API key (normally encrypted with Jasypt in properties). */
    private Api api = new Api();

    /** JWT signing key. */
    private Jwt jwt = new Jwt();

    @Data
    public static class Database {
        private String username = "app_user";
        private String password = "changeme";
        private String url      = "jdbc:postgresql://localhost:5432/appdb";
    }

    @Data
    public static class Api {
        private String stripeKey  = "sk_test_placeholder";
        private String sendgridKey = "SG.placeholder";
    }

    @Data
    public static class Jwt {
        private String secret     = "dev-jwt-secret-replace-in-prod";
        private long   expirationMs = 86_400_000; // 24 h
    }
}
