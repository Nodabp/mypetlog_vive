package com.mypetlog.common.core.security;

import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "com.mypetlog.jwt")
public class JwtProperties {
    private String secret;
    @Positive private long accessMinutes = 7;
    @Positive private long refreshDays = 15;

    @AssertTrue(message = "com.mypetlog.jwt.secret must provide an HMAC key of at least 32 bytes")
    public boolean isSigningKeyValid() {
        if (secret == null || secret.isBlank()) return false;
        try {
            signingKey();
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public SecretKey signingKey() {
        // Preserve the existing Base64-first, then raw UTF-8 key interpretation.
        try {
            return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        } catch (IllegalArgumentException e) {
            return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
    }
}
