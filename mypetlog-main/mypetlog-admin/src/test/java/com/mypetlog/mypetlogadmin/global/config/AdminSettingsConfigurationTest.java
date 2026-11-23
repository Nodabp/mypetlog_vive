package com.mypetlog.mypetlogadmin.global.config;

import com.mypetlog.common.core.file.FtpConfig;
import com.mypetlog.common.core.security.JwtProperties;
import com.mypetlog.common.core.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ComponentScan;
import com.mypetlog.common.core.config.CustomServletConfig;
import com.mypetlog.common.core.file.ThumbnailConfig;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.*;

class AdminSettingsConfigurationTest {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})
    @Import(AdminSettingsConfiguration.class)
    // Settings-only harness intentionally has no database or transaction manager.
    @ComponentScan(value="com.mypetlog.common.core", excludeFilters=@ComponentScan.Filter(
            type=org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
            classes={com.mypetlog.common.core.file.FtpRecoveryQueue.class,com.mypetlog.common.core.file.FtpRecoveryScheduling.class}))
    static class AdminAutoConfigurationHarness {}

    @Test
    void adminBindsSharedSettingsWithoutApiCredentials() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withUserConfiguration(AdminSettingsConfiguration.class)
                .withInitializer(context -> {
                    context.getEnvironment().setActiveProfiles("test");
                    new ConfigDataApplicationContextInitializer().initialize(context);
                }).run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(FtpConfig.class)
                            .doesNotHaveBean(JwtProperties.class).doesNotHaveBean(JwtTokenProvider.class);
                    assertThat(context.getEnvironment().getProperty("com.mypetlog.payment.toss.secret-key")).isNull();
                    assertThat(context.getEnvironment().getProperty("spring.security.oauth2.client.registration.google.client-id"))
                            .isNull();
                });
    }

    @Test
    void adminIgnoresOAuthCredentialsEvenWhenPresentInSharedLocalSettings() {
        new WebApplicationContextRunner()
                .withUserConfiguration(AdminAutoConfigurationHarness.class)
                .withPropertyValues(
                        "spring.security.oauth2.client.registration.google.client-id=test-only",
                        "spring.security.oauth2.client.registration.google.client-secret=test-only",
                        "spring.security.oauth2.client.registration.kakao.client-id=test-only",
                        "spring.security.oauth2.client.registration.kakao.redirect-uri=http://127.0.0.1/callback")
                .withInitializer(context -> {
                    context.getEnvironment().setActiveProfiles("test");
                    new ConfigDataApplicationContextInitializer().initialize(context);
                }).run(context -> assertThat(context).hasNotFailed()
                        .hasSingleBean(FtpConfig.class).hasSingleBean(ThumbnailConfig.class)
                        .hasSingleBean(CustomServletConfig.class)
                        .doesNotHaveBean(JwtProperties.class).doesNotHaveBean(JwtTokenProvider.class)
                        .doesNotHaveBean(ClientRegistrationRepository.class));
    }
}
