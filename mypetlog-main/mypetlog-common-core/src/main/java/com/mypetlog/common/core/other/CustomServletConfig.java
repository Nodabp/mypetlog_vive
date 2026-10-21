package com.mypetlog.common.core.other;

import com.mypetlog.common.core.config.FrontProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@RequiredArgsConstructor
public class CustomServletConfig implements WebMvcConfigurer {

    private final FrontProperties frontProperties;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
//                .allowedOrigins("*")
                .allowedOrigins(frontProperties.getUrl())
                .allowedMethods("HEAD", "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .maxAge(300)
                .allowCredentials(true)
                .allowedHeaders("Authorization","Cache-Control","Content-Type");
    }
}
