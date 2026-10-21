package com.mypetlog.common.core.other;

import jakarta.annotation.PostConstruct;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Configuration
@ConfigurationProperties(prefix = "com.mypetlog.image")
@Validated
@Getter
@Setter
public class ThumbnailConfig {

    @Min(1)
    private int thumbnailWidth;

    @Min(1)
    private int thumbnailHeight;

    @DecimalMin(value = "0.05")
    @DecimalMax(value = "1.0")
    private double quality = 0.85;

    @Positive
    private long maxSizeMb = 10; // 업로드 허용 최대 용량(MB)

    @NotEmpty
    private List<@Pattern(regexp = "^[A-Za-z0-9]+$") String> allowedExtensions;

    @PostConstruct
    public void normalize() {
        if (allowedExtensions != null) {
            allowedExtensions = allowedExtensions.stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(s -> s.replace(".", "").toLowerCase(Locale.ROOT))
                    .distinct()
                    .collect(Collectors.toList());
        } else {
            allowedExtensions = Collections.emptyList();
        }
    }

    public long getMaxSizeBytes() {
        return maxSizeMb * 1024L * 1024L;
    }

    public boolean isExtensionAllowed(String filenameOrExt) {
        if (filenameOrExt == null) return false;
        String ext = filenameOrExt.contains(".")
                ? filenameOrExt.substring(filenameOrExt.lastIndexOf('.') + 1)
                : filenameOrExt;
        ext = ext.toLowerCase(Locale.ROOT).replace(".", "");
        return allowedExtensions.contains(ext);
    }
}


