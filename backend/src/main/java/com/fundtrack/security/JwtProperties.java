package com.fundtrack.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param secret HMAC signing key; must be at least 32 bytes. Supplied from SSM Parameter Store in AWS.
 * @param ttl    how long an access token stays valid
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration ttl) {
    public JwtProperties {
        if (secret == null || secret.getBytes().length < 32) {
            throw new IllegalStateException("app.jwt.secret must be at least 32 bytes");
        }
        if (ttl == null) {
            ttl = Duration.ofHours(8);
        }
    }
}
