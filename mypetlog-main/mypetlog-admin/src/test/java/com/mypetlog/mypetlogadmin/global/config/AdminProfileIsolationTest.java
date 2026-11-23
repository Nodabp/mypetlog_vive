package com.mypetlog.mypetlogadmin.global.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class AdminProfileIsolationTest {
    @TempDir Path directory;

    private StandardEnvironment load(String profile, Path local, Map<String, Object> variables) {
        var environment = new StandardEnvironment();
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource("systemEnvironment", variables));
        var settings = new HashMap<String, Object>();
        settings.put("spring.config.location", "classpath:/application.properties");
        settings.put("spring.profiles.active", profile);
        settings.put("MYPETLOG_LOCAL_CONFIG", local.toAbsolutePath().toString().replace('\\', '/'));
        environment.getPropertySources().addFirst(new MapPropertySource("test-launcher", settings));
        ConfigDataEnvironmentPostProcessor.applyTo(environment);
        return environment;
    }

    private Path personalConfig() throws Exception {
        Path file = directory.resolve("personal.properties");
        Files.writeString(file, "com.mypetlog.front.url=http://personal.invalid\ncom.mypetlog.jwt.secret=personal-sentinel\n");
        return file;
    }

    @ParameterizedTest
    @ValueSource(strings = {"test", "prod"})
    void nonLocalProfilesNeverImportPersonalFile(String profile) throws Exception {
        var environment = load(profile, personalConfig(), Map.of());
        assertThat(environment.getProperty("com.mypetlog.front.url")).isNotEqualTo("http://personal.invalid");
        assertThat(environment.getProperty("com.mypetlog.jwt.secret")).isNotEqualTo("personal-sentinel");
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(environment.getProperty("spring.jpa.show-sql")).isEqualTo("false");
    }

    @Test
    void localReadsExternalFileAndEnvironmentOverridesIt() throws Exception {
        var environment = load("local", personalConfig(), Map.of("COM_MYPETLOG_FRONT_URL", "http://environment.invalid"));
        assertThat(environment.getProperty("com.mypetlog.front.url")).isEqualTo("http://environment.invalid");
        assertThat(environment.getProperty("com.mypetlog.jwt.secret")).isEqualTo("personal-sentinel");
        assertThat(environment.getProperty("spring.jpa.show-sql")).isEqualTo("true");
    }

    @Test
    void localRequiresItsExternalFile() {
        assertThatThrownBy(() -> load("local", directory.resolve("missing.properties"), Map.of()))
                .isInstanceOf(RuntimeException.class);
    }
}
