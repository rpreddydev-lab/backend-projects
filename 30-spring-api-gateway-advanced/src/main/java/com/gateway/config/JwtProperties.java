package com.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Binds {@code gateway.jwt.*} properties from application.yml.
 *
 * Properties:
 *   gateway.jwt.secret — HMAC-SHA signing secret (min 32 chars recommended)
 *   gateway.jwt.expiration-ms — token validity in ms (default 1 hour)
 */
@Component
@ConfigurationProperties(prefix = "gateway.jwt")
public class JwtProperties {

    private String secret  = "default-secret-key-for-testing-purposes-only-32chars";
    private long   expirationMs = 3_600_000L; // 1 hour

    public String getSecret()                     { return secret;          }
    public void   setSecret(String secret)        { this.secret = secret;   }
    public long   getExpirationMs()               { return expirationMs;    }
    public void   setExpirationMs(long ms)        { this.expirationMs = ms; }
}
