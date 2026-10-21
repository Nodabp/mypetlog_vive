package com.mypetlog.mypetlogapi.config;

import com.mypetlog.common.core.config.RuntimeSettingsValidator;
import com.mypetlog.common.core.config.SharedSettingsConfiguration;
import com.mypetlog.common.core.security.JwtProperties;
import com.mypetlog.common.core.security.JwtTokenProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@Import(SharedSettingsConfiguration.class)
@EnableConfigurationProperties({JwtProperties.class, TossProperties.class})
public class ApiSettingsConfiguration {
    @Bean
    public static RuntimeSettingsValidator apiRuntimeSettingsValidator(Environment environment) {
        return new RuntimeSettingsValidator(environment, true);
    }

    @Bean
    public JwtTokenProvider jwtTokenProvider(JwtProperties properties) {
        return new JwtTokenProvider(properties);
    }
}
