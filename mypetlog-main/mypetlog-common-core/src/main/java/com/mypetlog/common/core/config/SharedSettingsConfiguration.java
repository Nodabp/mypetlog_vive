package com.mypetlog.common.core.config;

import com.mypetlog.common.core.file.FtpConfig;
import com.mypetlog.common.core.file.ThumbnailConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import com.mypetlog.common.core.file.*;

// Explicitly imported by each executable application; not component-scanned.
@EnableConfigurationProperties({FrontProperties.class, StorageProperties.class, ThumbnailConfig.class})
@org.springframework.context.annotation.Import(SharedSettingsConfiguration.LegacyFtp.class)
public class SharedSettingsConfiguration {
    @Configuration(proxyBeanMethods=false)
    @ConditionalOnProperty(name="com.mypetlog.storage.driver",havingValue="ftp",matchIfMissing=true)
    @EnableConfigurationProperties(FtpConfig.class)
    static class LegacyFtp {
        @Bean ObjectStorage ftpStorage(FtpConfig config) { return new FtpObjectStorage(config); }
    }
    @Bean
    @ConditionalOnProperty(name="com.mypetlog.storage.driver",havingValue="local")
    public ObjectStorage localStorage(StorageProperties properties) throws java.io.IOException {
        return new LocalObjectStorage(properties);
    }
    @Bean
    public CustomServletConfig customServletConfig(FrontProperties frontProperties) {
        return new CustomServletConfig(frontProperties);
    }
}
