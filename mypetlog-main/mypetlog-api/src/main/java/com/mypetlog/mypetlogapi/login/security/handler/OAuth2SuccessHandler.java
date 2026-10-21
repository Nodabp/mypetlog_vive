package com.mypetlog.mypetlogapi.login.security.handler;

import com.mypetlog.entity.user.AuthToken;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.login.AuthService;
import com.mypetlog.mypetlogapi.login.jwt.JwtTokensDTO;
import com.mypetlog.mypetlogapi.login.security.oAuth2.CustomOAuth2User;
import com.mypetlog.mypetlogapi.repository.loginRepository.AuthTokenAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Optional;


@Log4j2
@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final UserAPIRepository userRepository;
    private final AuthService authService;
    private final AuthTokenAPIRepository authTokenAPIRepository;

    @Value("${com.mypetlog.front.url}")
    private String frontUrl;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException {

        log.info("--------------------------- onAuthenticationSuccess(start) ---------------------------");

        CustomOAuth2User oAuth2User = (CustomOAuth2User) authentication.getPrincipal();
        Users user = userRepository.findByEmail(oAuth2User.getEmail())
                .orElseThrow(() -> new IllegalStateException("User not found"));

        List<String> roles = List.of("USER"); // 추후 DB 기반

        boolean rememberMe = Boolean.parseBoolean(Optional.ofNullable(request.getParameter("rememberMe")).orElse("false"));

        String provider = authTokenAPIRepository.findByUsers(user)
                .map(AuthToken::getProvider)
                .orElse(oAuth2User.getProvider());

        JwtTokensDTO tokens = authService.issueTokens(user, provider, roles, rememberMe);

        ResponseCookie refresh = ResponseCookie.from("refreshToken", tokens.getRefreshToken())
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .path("/")
                .maxAge(tokens.getRefreshMaxAgeSec())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, refresh.toString());

        response.sendRedirect(frontUrl + "/oauth/callback");

        log.info("--------------------------- onAuthenticationSuccess(end) ---------------------------");
    }
}
