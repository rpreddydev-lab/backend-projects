package com.vaultsecrets.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Demonstrates how secrets are wired from different sources depending on the active profile.
 *
 * <p>
 * Profile "vault"  → spring-cloud-vault pulls secrets from HashiCorp Vault.<br>
 * Profile "aws"    → would use AWS Secrets Manager (not wired here, conceptual).<br>
 * Default          → properties file / Jasypt-encrypted values used.
 * </p>
 */
@Configuration
@EnableConfigurationProperties(AppSecretsProperties.class)
@Slf4j
public class SecretsConfiguration {

    /**
     * In a real Vault-connected app, this bean would refresh secrets
     * via Spring Cloud Vault's VaultTemplate.
     * Here we just log the active config strategy.
     */
    @Bean
    @Profile("!vault")
    public String secretsStrategy() {
        log.info("Secrets strategy: LOCAL / JASYPT-ENCRYPTED (Vault disabled)");
        return "local-jasypt";
    }
}
