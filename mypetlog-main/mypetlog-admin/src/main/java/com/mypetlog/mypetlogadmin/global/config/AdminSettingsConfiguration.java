package com.mypetlog.mypetlogadmin.global.config;

import com.mypetlog.common.core.config.RuntimeSettingsValidator;
import com.mypetlog.common.core.config.SharedSettingsConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@Import(SharedSettingsConfiguration.class)
public class AdminSettingsConfiguration {
    @Bean
    public static RuntimeSettingsValidator adminRuntimeSettingsValidator(Environment environment) {
        return new RuntimeSettingsValidator(environment, false);
    }
}
