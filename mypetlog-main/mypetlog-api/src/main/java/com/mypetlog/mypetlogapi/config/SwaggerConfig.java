package com.mypetlog.mypetlogapi.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "MyPetLog API",
                version = "v1",
                description = "마이펫로그 REST API"
        ),
        servers = {
                @Server(url = "/", description = "Local Dev Server"),
                @Server(url = "https://api.mypetlog.com", description = "Production Server")
        }
)
public class SwaggerConfig {

    // REST API 그룹핑
    @Bean
    public GroupedOpenApi restApi() {
        return GroupedOpenApi.builder()
                .group("ALL API")
                .pathsToMatch("/api/**")
                .build();
    }

    @Bean
    public GroupedOpenApi shopOrderApi() {
        return GroupedOpenApi.builder()
                .group("Shop & Order & Payment")
                .pathsToMatch(
                        "/api/shop/**",
                        "/api/order/items/**",
                        "/api/user/coupons/**",
                        "/api/points/**",
                        "/api/review-files/**",
                        "/api/payment/**",
                        "/api/product-files/**"
                )
                .build();
    }

    @Bean
    public GroupedOpenApi boardApi() {
        return GroupedOpenApi.builder()
                .group("Board")
                .pathsToMatch(
                        "/api/boards/**"
                )
                .build();
    }
    @Bean
    public GroupedOpenApi marketApi() {
        return GroupedOpenApi.builder()
                .group("Market")
                .pathsToMatch(
                        "/api/market/**"
                )
                .build();
    }
    @Bean
    public GroupedOpenApi authApi() {
        return GroupedOpenApi.builder()
                .group("Auth & OAuth")
                .pathsToMatch(
                        "/api/auth/**",
                        "/api/oauth/**"
                )
                .build();
    }
    @Bean
    public GroupedOpenApi userAndPetApi() {
        return GroupedOpenApi.builder()
                .group("User & Pet & Member")
                .pathsToMatch(
                        "/api/user/**",
                        "/api/pet-types/**",
                        "/api/pet/**",
                        "/api/members/**"
                )
                .build();
    }

    @Bean
    public GroupedOpenApi systemApi() {
        return GroupedOpenApi.builder()
                .group("System")
                .pathsToMatch("/api/files/**")
                .build();
    }


    // JWT 인증 스키마
    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .addSecurityItem(new SecurityRequirement().addList("JWT"))
                .components(new Components().addSecuritySchemes("JWT",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                ));
    }
}