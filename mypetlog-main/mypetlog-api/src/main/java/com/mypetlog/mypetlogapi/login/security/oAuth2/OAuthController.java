package com.mypetlog.mypetlogapi.login.security.oAuth2;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/oauth")
@Tag(name = "OAuth2", description = "소셜 로그인 API")
public class OAuthController {

    @Operation(summary = "Kakao 로그인 URL 반환", description = "Kakao OAuth2 로그인 URL을 반환합니다.")
    @GetMapping("/kakao")
    public ResponseEntity<String> getKakaoLoginUrl(HttpServletRequest request) {
        /* 단순 반환 로직이므로 ApiResponse 미반환 */
        String baseUrl = request.getRequestURL().toString().replace(request.getRequestURI(), "");
        String kakaoLoginUrl = baseUrl + "/oauth2/authorization/kakao";

        return ResponseEntity.ok(kakaoLoginUrl);
    }

    @Operation(summary = "Google 로그인 URL 반환", description = "Google OAuth2 로그인 URL을 반환합니다.")
    @GetMapping("/google")
    public ResponseEntity<String> getGoogleLoginUrl(HttpServletRequest request) {
        /* 단순 반환 로직이므로 ApiResponse 미반환 */
        String baseUrl = request.getRequestURL().toString().replace(request.getRequestURI(), "");
        String googleLoginUrl = baseUrl + "/oauth2/authorization/google";

        return ResponseEntity.ok(googleLoginUrl);
    }
}