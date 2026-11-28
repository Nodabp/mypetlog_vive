package com.mypetlog.common.core.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.env.Environment;
import org.springframework.boot.context.properties.bind.Binder;

import java.net.URI;
import java.util.Arrays;
import java.util.Set;

/** Runs before application beans or connection pools are instantiated. Never includes values in errors. */
public class RuntimeSettingsValidator implements BeanFactoryPostProcessor {
    private static final Set<String> RUNTIME_PROFILES = Set.of("local", "test", "prod");
    private final Environment environment;
    private final boolean api;

    public RuntimeSettingsValidator(Environment environment, boolean api) {
        this.environment = environment;
        this.api = api;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        long count = Arrays.stream(environment.getActiveProfiles()).filter(RUNTIME_PROFILES::contains).count();
        if (count != 1) {
            throw new IllegalStateException("Activate exactly one runtime profile: local, test, or prod");
        }
        require("spring.datasource.url");
        require("spring.datasource.username");
        require("spring.datasource.password");
        require("com.mypetlog.front.url");
        String driver=setting("com.mypetlog.storage.driver");
        if(driver==null || "ftp".equals(driver)) {
            for (String field : Set.of("host", "username", "password", "base-dir", "public-base")) require("com.mypetlog.ftp." + field);
        } else if("local".equals(driver)) {
            for(String field:Set.of("namespace","root","public-base")) require("com.mypetlog.storage."+field);
            requireHttpUri("com.mypetlog.storage.public-base");
        } else throw new IllegalStateException("Unsupported com.mypetlog.storage.driver");
        if (api) {
            require("com.mypetlog.jwt.secret");
            require("com.mypetlog.payment.toss.secret-key");
            for (String provider : Set.of("google", "kakao")) {
                String prefix = "spring.security.oauth2.client.registration." + provider + ".";
                require(prefix + "client-id");
                requireHttpUri(prefix + "redirect-uri");
            }
            require("spring.security.oauth2.client.registration.google.client-secret");
        }
    }

    private void require(String key) {
        String value = setting(key);
        if (value == null || value.isBlank()) throw new IllegalStateException("Required setting is missing: " + key);
    }

    private void requireHttpUri(String key) {
        require(key);
        try {
            URI uri = URI.create(setting(key));
            if (("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null && uri.getFragment() == null) return;
        } catch (IllegalArgumentException ignored) {
            // Only the setting name is exposed, not its value.
        }
        throw new IllegalStateException("Setting must be an HTTP(S) URI: " + key);
    }

    private String setting(String key) {
        return Binder.get(environment).bind(key, String.class).orElse(null);
    }
}
