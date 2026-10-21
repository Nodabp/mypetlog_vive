package com.mypetlog.common.core.config;

import jakarta.validation.constraints.AssertTrue;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "com.mypetlog.front")
public class FrontProperties {
    private String url;

    public String getUrl() {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    @AssertTrue(message = "com.mypetlog.front.url must be an HTTP(S) origin without a path")
    public boolean isOriginValid() {
        if (url == null || url.isBlank()) return false;
        try {
            URI uri = URI.create(url);
            return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null
                    && uri.getQuery() == null && uri.getFragment() == null
                    && (uri.getPath().isEmpty() || "/".equals(uri.getPath()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
