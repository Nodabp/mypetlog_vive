package com.mypetlog.common.core.other;

import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "com.mypetlog.ftp")
@Getter
@Setter
public class FtpConfig {

    @NotBlank private String host;
    @Min(1) @Max(65535) private int port = 21;
    @NotBlank private String baseDir; // 기본주소
    private String publicBase; // url 서비스용

    @NotBlank private String username;
    private String password;

    @AssertTrue(message = "com.mypetlog.ftp.password is required")
    public boolean isPasswordConfigured() {
        return password != null && !password.isBlank();
    }

    @AssertTrue(message = "com.mypetlog.ftp.public-base must be an HTTP(S) URL")
    public boolean isPublicBaseValid() {
        if (publicBase == null || publicBase.isBlank()) return false;
        try {
            java.net.URI uri = java.net.URI.create(publicBase);
            return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null
                    && uri.getQuery() == null && uri.getFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public String buildPublicUrl(String storagePath) {
        return String.format(
                "%s/%s",
                StringUtils.stripEnd(publicBase, "/"),
                StringUtils.stripStart(storagePath, "/")
        );
    }
}
