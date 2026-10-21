package com.mypetlog.mypetlogapi.login;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.security.JwtTokenProvider;
import com.mypetlog.entity.user.AuthToken;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.login.jwt.JwtRequestDTO;
import com.mypetlog.mypetlogapi.login.jwt.JwtResponseDTO;
import com.mypetlog.mypetlogapi.login.loginDto.LoginMeResDTO;
import com.mypetlog.mypetlogapi.login.loginDto.LoginRequestDTO;
import com.mypetlog.mypetlogapi.login.jwt.JwtTokensDTO;
import com.mypetlog.mypetlogapi.login.security.oAuth2.CustomOAuth2User;
import com.mypetlog.mypetlogapi.repository.loginRepository.AuthTokenAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.jetbrains.annotations.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Tag(name = "Login API", description = "로그인 관련 API")
@Log4j2
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserQueryService userQueryService;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserAPIRepository userRepository;
    private final AuthTokenAPIRepository authTokenRepository;
    private final AuthenticationManager authenticationManager;

    @Operation(summary = "로그인")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<JwtResponseDTO>> login(@RequestBody LoginRequestDTO request,
                                                             HttpServletResponse response

    ) {

        // 1. 인증 시도 (AuthService가 아닌 Controller에서 수행 // 순환 끊기는지 확인)
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();

        // 2. 사용자 조회
        Users user = userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        String provider = authTokenRepository.findByUsers(user)
                .map(AuthToken::getProvider).orElse("internal"); // provider 조회.

        // 3. 권한 매핑
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
                .distinct()
                .toList();

        // 4. 토큰 발급
        JwtTokensDTO tokens = authService.issueTokens(user, provider, roles, request.isRememberMe());

        log.info("login access {}", tokens.getAccessToken());
        log.info("login refresh {}", tokens.getRefreshToken());

        // 5. Refresh 토큰 쿠키 세팅
        return getApiResponseResponseEntity(response, tokens);
    }

    @Operation(summary = "로그아웃")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            HttpServletRequest request,
            HttpServletResponse response,
            @CookieValue(value = "refreshToken", required = false) String cookieToken,
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        authService.logout(authHeader, cookieToken);

        // invalidate session, clear security context
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext(); // 시큐리티 콘텍스트 홀더도 제거

        // 쿠키 삭제
        ResponseCookie deleteCookie = ResponseCookie.from("refreshToken", "")
                .path("/")
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .maxAge(0)
                .build();
        ResponseCookie delJsession = ResponseCookie.from("JSESSIONID", "")
                .path("/")
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .maxAge(0)
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, delJsession.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, deleteCookie.toString());

        return ResponseEntity.ok(ApiResponse.success(null,"로그아웃 완료"));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<JwtResponseDTO>> refreshAccessToken(
            @CookieValue(value = "refreshToken", required = false) String cookieToken, // 쿠키에서 읽어옴
            @RequestBody(required = false) JwtRequestDTO req, // 기존 로직 추후 다시 사용을 위해 그대로 유지
            @RequestHeader(value = "Authorization", required = false) String authHeader, // 기존 로직 추후 다시 사용을 위해 그대로 유지
            HttpServletResponse response
    ) {
        if(cookieToken == null) log.error("/refresh........................ 들어온 토큰 값이 없습니다. ");

        // 프로바이더 로딩
        String provided = (cookieToken != null) ? cookieToken
                : (req != null && req.getRefreshToken() != null) ? req.getRefreshToken()
                : jwtTokenProvider.resolveBearer(authHeader);
        // 유효성 체크
        if (provided == null || provided.isBlank()) throw new CustomException(ErrorCode.UNAUTHORIZED);

        // 리프레시 메서드 호출
        JwtTokensDTO dto = authService.refreshAccessToken(provided);

        return getApiResponseResponseEntity(response, dto);
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<LoginMeResDTO>> getCurrentUser(
            @AuthenticationPrincipal Object principal) {
        String email = null;

        if (principal instanceof UserDetails userDetails) {
            email = userDetails.getUsername(); // 일반 로그인
        } else if (principal instanceof CustomOAuth2User customOAuth2User) {
            email = customOAuth2User.getName(); // 소셜 로그인
        }

        if (email == null) {
            log.info(" /me ....... 이메일이 비어 있습니다 ");
            throw new CustomException(ErrorCode.UNAUTHORIZED_USER);
        }

        log.info("/me ....... 요청한 사용자 이메일 = {}", email);

        Users user = userQueryService.getCurrentUserByEmail(email);

        return ResponseEntity.ok(ApiResponse.success(LoginMeResDTO.builder()
                .user(user)
                .build())
        );
    }

    @NotNull
    private ResponseEntity<ApiResponse<JwtResponseDTO>> getApiResponseResponseEntity(HttpServletResponse response, JwtTokensDTO dto) {
        /* 리프레시 토큰 저장 메서드 추출 */

        long maxAge = dto.getRefreshMaxAgeSec() != null ? dto.getRefreshMaxAgeSec() : (7L * 24 * 3600);

        ResponseCookie refreshCookie = ResponseCookie.from("refreshToken", dto.getRefreshToken())
                .httpOnly(true)
                .secure(false) // 운영 시 true
                .sameSite("Lax") // 운영 시 None + Secure
                .path("/")
                .maxAge(maxAge)
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());

        return ResponseEntity.ok(ApiResponse.success(new JwtResponseDTO(dto.getAccessToken())));
    }
}



