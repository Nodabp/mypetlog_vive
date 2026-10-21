package com.mypetlog.common.core.config;

import com.mypetlog.common.core.other.CustomServletConfig;
import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.other.ThumbnailConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

// Explicitly imported by each executable application; not component-scanned.
@EnableConfigurationProperties({FrontProperties.class, FtpConfig.class, ThumbnailConfig.class})
public class SharedSettingsConfiguration {
    @Bean
    public CustomServletConfig customServletConfig(FrontProperties frontProperties) {
        return new CustomServletConfig(frontProperties);
    }
}
