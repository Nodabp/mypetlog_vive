package com.mypetlog.mypetlogadmin.global.config;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdminTemplateContractTest {
    @Test
    void springExpressionsRenderAndEscapeUntrustedText() {
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(new StringTemplateResolver());
        var context = new Context(Locale.ROOT, Map.of("label", "<script>synthetic</script>", "count", 2));
        assertEquals("<p>&lt;script&gt;synthetic&lt;/script&gt;</p><span>3</span>",
                engine.process("<p th:text=\"${label}\">placeholder</p><span th:text=\"${count + 1}\">0</span>", context));
    }
}
