package com.mypetlog.mypetlogapi.config;

import jakarta.validation.constraints.AssertTrue;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "com.mypetlog.payment.toss")
public class TossProperties {
    private String secretKey;

    @AssertTrue(message = "com.mypetlog.payment.toss.secret-key is required")
    public boolean isSecretConfigured() {
        return secretKey != null && !secretKey.isBlank();
    }
}
