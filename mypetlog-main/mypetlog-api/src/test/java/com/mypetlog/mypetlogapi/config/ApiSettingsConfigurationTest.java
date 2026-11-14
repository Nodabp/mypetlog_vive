package com.mypetlog.mypetlogapi.config;

import com.mypetlog.common.core.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import com.mypetlog.common.core.other.CustomServletConfig;
import com.mypetlog.common.core.other.FtpConfig;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.*;

class ApiSettingsConfigurationTest {
    @TestConfiguration(proxyBeanMethods = false)
    @Import(ApiSettingsConfiguration.class)
    // Settings-only harness intentionally has no database or transaction manager.
    @ComponentScan(value="com.mypetlog.common.core", excludeFilters=@ComponentScan.Filter(
            type=org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
            classes={com.mypetlog.common.core.other.FtpRecoveryQueue.class,com.mypetlog.common.core.other.FtpRecoveryScheduling.class}))
    static class ApiScanHarness {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(ApiSettingsConfiguration.class)
            .withInitializer(context -> {
                context.getEnvironment().setActiveProfiles("test");
                new ConfigDataApplicationContextInitializer().initialize(context);
            });

    @Test
    void apiRegistersRequiredSettingsWithoutConnectingToExternalServices() {
        runner.run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(JwtTokenProvider.class).hasSingleBean(TossProperties.class);
            assertThat(context.getBean(TossProperties.class).getSecretKey()).isEqualTo("nonfunctional-test-fixture");
        });
    }

    @Test
    void paymentKeyIsRequired() {
        runner.withPropertyValues("com.mypetlog.payment.toss.secret-key=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void incompleteOAuthSettingsFailBeforeApplicationBeansAreCreated() {
        runner.withPropertyValues("spring.security.oauth2.client.registration.google.client-secret=")
                .run(context -> assertThat(context.getStartupFailure()).hasMessageContaining("google.client-secret"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "spring.datasource.url", "spring.datasource.username", "spring.datasource.password",
            "com.mypetlog.front.url", "com.mypetlog.ftp.host", "com.mypetlog.ftp.username",
            "com.mypetlog.ftp.password", "com.mypetlog.ftp.base-dir", "com.mypetlog.ftp.public-base",
            "com.mypetlog.jwt.secret", "com.mypetlog.payment.toss.secret-key",
            "spring.security.oauth2.client.registration.google.client-id",
            "spring.security.oauth2.client.registration.google.client-secret",
            "spring.security.oauth2.client.registration.google.redirect-uri",
            "spring.security.oauth2.client.registration.kakao.client-id",
            "spring.security.oauth2.client.registration.kakao.redirect-uri"
    })
    void everyRequiredSettingFailsBeforeConnectionBeansWithoutExposingSecrets(String key) {
        var created = new AtomicBoolean();
        runner.withPropertyValues(key + "= ")
                .withBean("connectionProbe", Object.class, () -> {
                    created.set(true);
                    return new Object();
                }).run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(created).isFalse();
                    var trace = new StringWriter();
                    context.getStartupFailure().printStackTrace(new PrintWriter(trace));
                    assertThat(trace.toString()).contains(key)
                            .doesNotContain("nonfunctional-test-fixture", "test_only");
                });
    }

    @Test
    void productionBindsStandardEnvironmentNamesWithoutPersonalFiles() {
        Map<String, Object> variables = Map.ofEntries(
                Map.entry("SPRING_DATASOURCE_URL", "jdbc:mysql://127.0.0.1:1/test"),
                Map.entry("SPRING_DATASOURCE_USERNAME", "test"), Map.entry("SPRING_DATASOURCE_PASSWORD", "test"),
                Map.entry("COM_MYPETLOG_FRONT_URL", "https://frontend.example.test"),
                Map.entry("COM_MYPETLOG_FTP_HOST", "127.0.0.1"), Map.entry("COM_MYPETLOG_FTP_USERNAME", "test"),
                Map.entry("COM_MYPETLOG_FTP_PASSWORD", "test"), Map.entry("COM_MYPETLOG_FTP_BASEDIR", "/test"),
                Map.entry("COM_MYPETLOG_FTP_PUBLICBASE", "https://files.example.test/files"),
                Map.entry("COM_MYPETLOG_JWT_SECRET", "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="),
                Map.entry("COM_MYPETLOG_PAYMENT_TOSS_SECRETKEY", "nonfunctional-production-fixture"),
                Map.entry("SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENTID", "test"),
                Map.entry("SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENTSECRET", "test"),
                Map.entry("SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_REDIRECTURI", "https://api.example.test/login/oauth2/code/google"),
                Map.entry("SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_KAKAO_CLIENTID", "test"),
                Map.entry("SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_KAKAO_REDIRECTURI", "https://api.example.test/login/oauth2/code/kakao"));
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class,
                        OAuth2ClientAutoConfiguration.class))
                .withUserConfiguration(ApiScanHarness.class)
                .withPropertyValues("spring.profiles.active=prod")
                .withInitializer(context -> {
                    context.getEnvironment().getPropertySources().addFirst(
                            new SystemEnvironmentPropertySource("systemEnvironment", variables));
                    context.getEnvironment().setActiveProfiles("prod");
                    new ConfigDataApplicationContextInitializer().initialize(context);
                }).run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(JwtTokenProvider.class);
                    assertThat(context).hasSingleBean(FtpConfig.class).hasSingleBean(CustomServletConfig.class)
                            .hasSingleBean(ClientRegistrationRepository.class);
                    var clients = context.getBean(ClientRegistrationRepository.class);
                    assertThat(clients.findByRegistrationId("google").getClientId()).isEqualTo("test");
                    assertThat(clients.findByRegistrationId("google").getClientSecret()).isEqualTo("test");
                    assertThat(clients.findByRegistrationId("kakao").getRedirectUri())
                            .isEqualTo("https://api.example.test/login/oauth2/code/kakao");
                    assertThat(context.getBean(TossProperties.class).getSecretKey()).isEqualTo("nonfunctional-production-fixture");
                    assertThat(context.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
                });
    }
}
