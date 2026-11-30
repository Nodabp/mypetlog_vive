package com.mypetlog.mypetlogapi.config;

import com.mypetlog.common.core.security.JwtTokenProvider;
import com.mypetlog.mypetlogapi.login.jwt.JwtAuthenticationFilter;
import com.mypetlog.mypetlogapi.login.security.CustomUserDetailsService;
import com.mypetlog.mypetlogapi.login.security.handler.Custom401Handler;
import com.mypetlog.mypetlogapi.login.security.handler.Custom403Handler;
import com.mypetlog.mypetlogapi.login.security.handler.OAuth2FailureHandler;
import com.mypetlog.mypetlogapi.login.security.handler.OAuth2SuccessHandler;
import com.mypetlog.mypetlogapi.login.security.oAuth2.CustomOAuth2UserService;
import com.mypetlog.mypetlogapi.repository.loginRepository.AuthTokenAPIRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class ApiSecurityConfig {

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final AuthTokenAPIRepository authTokenAPIRepository;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final OAuth2SuccessHandler oAuth2SuccessHandler;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain apiFilterChain(
            HttpSecurity http,
            OAuth2FailureHandler oAuth2FailureHandler,
            Custom401Handler custom401Handler,
            Custom403Handler custom403Handler
    ) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {
                }) // 필요 시 CORS 설정
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .authorizeHttpRequests(auth -> auth
                                .requestMatchers(
                                        "/api/auth/**",
                                        "/v3/api-docs/**",
                                        "/swagger-ui/**",
                                        "/swagger-ui.html",
                                        "/oauth2/**",
                                        "/login/oauth2/**",
                                        "/api/auth/refresh",
                                        "/api/auth/logout",
                                        "/api/signup"
                                ).permitAll()
                                // Raw provider IDs are not proof of social account ownership.
                                .requestMatchers("/api/members/social/**").denyAll()
                                .requestMatchers("/api/product-files/**").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST, "/api/shop/reviews/product/search").permitAll()
                                // 채팅 WebSocket 핸드셰이크. 인증은 STOMP CONNECT 프레임에서 한다(MarketChatStompInterceptor).
                                .requestMatchers(HttpMethod.GET, "/ws/chat").permitAll()
                                .requestMatchers("/api/shop/orders/**", "/api/shop/cart/**", "/api/order/items/**", "/api/payment/**").authenticated()
                                .requestMatchers("/api/market/transactions/**", "/api/market/favorites/**", "/api/market/products/my-products", "/api/chat/**").authenticated()
                                .requestMatchers(HttpMethod.GET, "/api/**").permitAll()

//                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
//                        .requestMatchers("/api/user/**").hasAnyRole("USER", "ADMIN")
                                .anyRequest().authenticated()
                )
                .oauth2Login(oauth -> oauth
                        .userInfoEndpoint(userInfo -> userInfo.userService(customOAuth2UserService))
                        .successHandler(oAuth2SuccessHandler)
                        .failureHandler(oAuth2FailureHandler)
                )
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint(custom401Handler)
                        .accessDeniedHandler(custom403Handler)
                )
                .addFilterBefore(
                        new JwtAuthenticationFilter(jwtTokenProvider, authTokenAPIRepository, userDetailsService, custom401Handler),
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}
