package com.mypetlog.common.core.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.*;

class RuntimeSettingsValidatorTest {
    private MockEnvironment environment(String... profiles) {
        var environment = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:mysql://127.0.0.1:1/test")
                .withProperty("spring.datasource.username", "test-only")
                .withProperty("spring.datasource.password", "private-test-value")
                .withProperty("com.mypetlog.front.url", "http://127.0.0.1:5173")
                .withProperty("com.mypetlog.ftp.host", "127.0.0.1")
                .withProperty("com.mypetlog.ftp.username", "test")
                .withProperty("com.mypetlog.ftp.password", "private-test-value")
                .withProperty("com.mypetlog.ftp.base-dir", "/test")
                .withProperty("com.mypetlog.ftp.public-base", "http://127.0.0.1/files");
        environment.setActiveProfiles(profiles);
        return environment;
    }

    @Test
    void requiresExactlyOneRuntimeProfile() {
        assertThatThrownBy(() -> new RuntimeSettingsValidator(environment(), false)
                .postProcessBeanFactory(new DefaultListableBeanFactory()))
                .hasMessageContaining("exactly one runtime profile");
        assertThatThrownBy(() -> new RuntimeSettingsValidator(environment("local", "prod"), false)
                .postProcessBeanFactory(new DefaultListableBeanFactory()))
                .hasMessageContaining("exactly one runtime profile");
    }

    @ParameterizedTest
    @ValueSource(strings = {"spring.datasource.url", "spring.datasource.username", "spring.datasource.password"})
    void requiresDatabaseSettingsWithoutPrintingValues(String key) {
        var environment = environment("test").withProperty(key, " ");
        assertThatThrownBy(() -> new RuntimeSettingsValidator(environment, false)
                .postProcessBeanFactory(new DefaultListableBeanFactory()))
                .hasMessageContaining(key).hasMessageNotContaining("private-test-value");
    }

    @Test
    void adminDoesNotRequireApiCredentials() {
        assertThatCode(() -> new RuntimeSettingsValidator(environment("prod"), false)
                .postProcessBeanFactory(new DefaultListableBeanFactory())).doesNotThrowAnyException();
    }

    @Test
    void apiRequiresBothOAuthProviders() {
        var environment = environment("test")
                .withProperty("com.mypetlog.jwt.secret", "test-key-not-used")
                .withProperty("com.mypetlog.payment.toss.secret-key", "private-test-value")
                .withProperty("spring.security.oauth2.client.registration.google.client-id", "google-test")
                .withProperty("spring.security.oauth2.client.registration.google.client-secret", "private-test-value")
                .withProperty("spring.security.oauth2.client.registration.google.redirect-uri", "http://127.0.0.1/callback")
                .withProperty("spring.security.oauth2.client.registration.kakao.client-id", "kakao-test")
                .withProperty("spring.security.oauth2.client.registration.kakao.redirect-uri", "invalid-private-uri");
        assertThatThrownBy(() -> new RuntimeSettingsValidator(environment, true)
                .postProcessBeanFactory(new DefaultListableBeanFactory()))
                .hasMessageContaining("kakao.redirect-uri").hasMessageNotContaining("invalid-private-uri")
                .hasMessageNotContaining("private-test-value");
    }
}
