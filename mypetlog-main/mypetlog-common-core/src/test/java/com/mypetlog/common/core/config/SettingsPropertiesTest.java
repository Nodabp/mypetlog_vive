package com.mypetlog.common.core.config;

import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.other.ThumbnailConfig;
import com.mypetlog.common.core.security.JwtProperties;
import com.mypetlog.common.core.security.JwtTokenProvider;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class SettingsPropertiesTest {
    private static final String KEY = "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=";
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(PropertiesConfiguration.class)
            .withPropertyValues(
                    "com.mypetlog.front.url=http://127.0.0.1:5173",
                    "com.mypetlog.ftp.host=127.0.0.1", "com.mypetlog.ftp.port=21",
                    "com.mypetlog.ftp.base-dir=/test", "com.mypetlog.ftp.username=test",
                    "com.mypetlog.ftp.password=private-test-ftp-password",
                    "com.mypetlog.ftp.public-base=http://127.0.0.1/files",
                    "com.mypetlog.image.thumbnail-width=300", "com.mypetlog.image.thumbnail-height=300",
                    "com.mypetlog.image.allowed-extensions=JPG,png",
                    "com.mypetlog.jwt.secret=" + KEY);

    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties({FrontProperties.class, FtpConfig.class, ThumbnailConfig.class, JwtProperties.class})
    static class PropertiesConfiguration {}

    @Test
    void bindsAndNormalizesSettings() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(FtpConfig.class).getPort()).isEqualTo(21);
            assertThat(context.getBean(ThumbnailConfig.class).getAllowedExtensions()).containsExactly("jpg", "png");
            assertThat(context.getBean(JwtProperties.class).getAccessMinutes()).isEqualTo(7);
            assertThat(context.getBean(JwtProperties.class).getRefreshDays()).isEqualTo(15);
        });
    }

    @Test
    void standardEnvironmentNamesOverrideFileProperties() {
        runner.withInitializer(context -> context.getEnvironment().getPropertySources().addFirst(
                new SystemEnvironmentPropertySource("systemEnvironment", Map.of(
                        "COM_MYPETLOG_JWT_ACCESSMINUTES", "11", "COM_MYPETLOG_FTP_PORT", "2121"))))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(JwtProperties.class).getAccessMinutes()).isEqualTo(11);
                    assertThat(context.getBean(FtpConfig.class).getPort()).isEqualTo(2121);
                });
    }

    @Test
    void rejectsInvalidPortOriginAndImageDimensions() {
        for (String property : List.of("com.mypetlog.ftp.port=0", "com.mypetlog.front.url=https://example.test/path",
                "com.mypetlog.image.thumbnail-width=0", "com.mypetlog.jwt.access-minutes=0")) {
            runner.withPropertyValues(property).run(context -> assertThat(context).hasFailed());
        }
    }

    @Test
    void rejectsWeakKeyWithoutIncludingItInErrors() {
        runner.withPropertyValues("com.mypetlog.jwt.secret=weak-private-value")
                .run(context -> {
                    assertThat(context).hasFailed();
                    var trace = new StringWriter();
                    context.getStartupFailure().printStackTrace(new PrintWriter(trace));
                    assertThat(trace.toString()).contains("signingKeyValid").doesNotContain("weak-private-value");
                });
    }

    @Test
    void tokenSignatureAndLifetimesRemainCompatible() {
        runner.run(context -> {
            var provider = new JwtTokenProvider(context.getBean(JwtProperties.class));
            provider.init();
            String token = provider.createAccessToken("test-user", List.of("USER"));
            var claims = Jwts.parser().verifyWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(KEY)))
                    .build().parseSignedClaims(token).getPayload();
            assertThat(claims.getSubject()).isEqualTo("test-user");
            assertThat(Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant()))
                    .isEqualTo(Duration.ofMinutes(7));
            assertThat(provider.getClaims(provider.createRefreshToken("test-user")).getExpiration())
                    .isAfter(new Date(System.currentTimeMillis() + Duration.ofDays(14).toMillis()));
        });
    }

    @Test
    void malformedBase64KeepsExistingRejectionWithoutExposingKey() {
        String rawKey = "raw-key!012345678901234567890123456789";
        runner.withPropertyValues("com.mypetlog.jwt.secret=" + rawKey).run(context -> {
            // The existing decoder throws DecodingException, not IllegalArgumentException.
            // Preserve this behavior rather than changing signing-key interpretation during configuration work.
            assertThat(context).hasFailed();
            var trace = new StringWriter();
            context.getStartupFailure().printStackTrace(new PrintWriter(trace));
            assertThat(trace.toString()).contains("signingKeyValid").doesNotContain(rawKey);
        });
    }
}
