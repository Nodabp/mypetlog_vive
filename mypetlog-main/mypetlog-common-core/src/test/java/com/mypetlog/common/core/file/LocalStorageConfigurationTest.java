package com.mypetlog.common.core.file;

import com.mypetlog.common.core.config.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.*;

class LocalStorageConfigurationTest {
    @TempDir Path root;
    @Configuration(proxyBeanMethods=false) @Import(SharedSettingsConfiguration.class)
    static class Harness {
        @Bean static RuntimeSettingsValidator validator(Environment environment){return new RuntimeSettingsValidator(environment,false);}
    }
    ApplicationContextRunner runner(){return new ApplicationContextRunner().withUserConfiguration(Harness.class)
            .withInitializer(context->context.getEnvironment().setActiveProfiles("test"))
            .withPropertyValues("spring.datasource.url=jdbc:mysql://127.0.0.1:1/test","spring.datasource.username=test","spring.datasource.password=test",
                    "com.mypetlog.front.url=http://localhost:5173","com.mypetlog.storage.driver=local","com.mypetlog.storage.namespace=test",
                    "com.mypetlog.storage.root="+root.toString().replace('\\','/'),"com.mypetlog.storage.public-base=http://localhost:8090/uploads",
                    "com.mypetlog.image.thumbnail-width=32","com.mypetlog.image.thumbnail-height=32","com.mypetlog.image.max-size-mb=10",
                    "com.mypetlog.image.allowed-extensions=png,jpg","com.mypetlog.image.quality=0.85");}
    @Test void startsWithoutAnyFtpSettings(){runner().run(context->assertThat(context).hasNotFailed().hasSingleBean(ObjectStorage.class).doesNotHaveBean(FtpConfig.class));}
    @Test void rejectsUnknownDriver(){runner().withPropertyValues("com.mypetlog.storage.driver=unknown").run(context->assertThat(context).hasFailed());}
    @Test void requiresPersistentRoot(){runner().withPropertyValues("com.mypetlog.storage.root=").run(context->assertThat(context).hasFailed());}
}
