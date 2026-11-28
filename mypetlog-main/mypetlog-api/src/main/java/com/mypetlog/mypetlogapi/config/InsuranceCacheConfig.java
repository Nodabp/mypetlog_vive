package com.mypetlog.mypetlogapi.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * Turns on Spring Cache. The Caffeine cache manager comes from Boot auto-configuration and the
 * {@code spring.cache.*} settings in application.properties (cache name insurance-explanations).
 */
@Configuration
@EnableCaching
public class InsuranceCacheConfig {
    public static final String EXPLANATION_CACHE = "insurance-explanations";
}
