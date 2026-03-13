package com.vaultsecrets.env;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Demonstrates Spring's Environment abstraction for accessing
 * properties from any source (env vars, system properties, application.yml,
 * Vault, AWS Parameter Store, etc.) uniformly.
 */
@Service
@Slf4j
public class EnvironmentSecretsService {

    private final Environment env;

    public EnvironmentSecretsService(Environment env) {
        this.env = env;
    }

    /**
     * Safe info — shows active profiles and key property sources, never exposes secret values.
     */
    public Map<String, Object> getEnvironmentInfo() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("activeProfiles",   env.getActiveProfiles().length > 0
                                      ? env.getActiveProfiles()
                                      : new String[]{"default"});
        m.put("defaultProfiles",  env.getDefaultProfiles());
        m.put("port",             env.getProperty("server.port", "8119"));
        m.put("appName",          env.getProperty("spring.application.name", "unknown"));
        m.put("vaultEnabled",     env.getProperty("spring.cloud.vault.enabled", "false"));
        m.put("jasyptConfigured", env.containsProperty("jasypt.encryptor.password"));
        m.put("explanation",
              "Spring Environment abstracts property sources: system env vars, " +
              "application.yml, Vault PropertySource, AWS SSM, etc. " +
              "Beans use @Value or @ConfigurationProperties without knowing the source.");
        return m;
    }

    /**
     * Shows the priority order of Spring property sources.
     */
    public Map<String, Object> getPropertySourcePriority() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("priority_1", "System environment variables (highest, from OS)");
        m.put("priority_2", "JVM system properties (-Dprop=value)");
        m.put("priority_3", "Spring Cloud Config Server / Vault PropertySource");
        m.put("priority_4", "application-{profile}.yml / .properties");
        m.put("priority_5", "application.yml / application.properties (lowest)");
        m.put("override_tip",
              "Env vars always win. Set JASYPT_ENCRYPTOR_PASSWORD as an env var " +
              "so it is never stored in code or config files.");
        return m;
    }

    /**
     * Demonstrates that secrets should be resolved at call time, not stored in fields.
     * Returns a masked view of a simulated secret lookup.
     */
    public Map<String, Object> secretLookupDemo(String propertyKey) {
        // Safe: we only resolve — never log raw secret values
        boolean exists = env.containsProperty(propertyKey);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key",    propertyKey);
        m.put("exists", exists);
        m.put("tip",    "Never log or return raw secret values. Mask all sensitive output.");
        if (exists) {
            String val = env.getProperty(propertyKey, "");
            m.put("valueMasked", val.length() > 4
                    ? val.substring(0, 2) + "****" + val.substring(val.length() - 2)
                    : "****");
        }
        return m;
    }
}
