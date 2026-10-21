package com.mypetlog.mypetlogapi.login;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.security.JwtTokenProvider;
import com.mypetlog.entity.user.AuthToken;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.login.loginDto.UserWithRoleDTO;
import com.mypetlog.mypetlogapi.login.jwt.JwtTokensDTO;
import com.mypetlog.mypetlogapi.repository.loginRepository.AuthTokenAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import io.jsonwebtoken.Claims;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Log4j2
@Service
@RequiredArgsConstructor
public class AuthService {

    private final JwtTokenProvider jwtTokenProvider;
    private final AuthTokenAPIRepository authTokenRepository;
    private final UserAPIRepository usersRepository;

    @Transactional
    public void logout(String authHeader, String cookieToken) {
        String token = jwtTokenProvider.resolveBearer(authHeader);

        if (token == null || token.isBlank() || !jwtTokenProvider.validate(token)) {
            // accessToken이 없거나 유효하지 않으면 refreshToken으로 시도
            if (cookieToken == null || cookieToken.isBlank() || !jwtTokenProvider.validate(cookieToken)) {
                throw new CustomException(ErrorCode.UNAUTHORIZED);
            }
            token = cookieToken;
        }

        String subject = jwtTokenProvider.getClaimSubject(token);
        log.info("logout-subject: {}", subject);

        Users user = usersRepository.findByEmail(subject)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHORIZED));
        log.info("logout-user: {}", user);

        List<AuthToken> tokens = authTokenRepository.findAllByUsers(user);
        tokens.forEach(t -> t.setRevoked(true));

        log.info("로그아웃 완료: {}", subject);
    }

    @Transactional
    public JwtTokensDTO issueTokens(Users user, String provider, List<String> roles, boolean rememberMe) {

        // 토큰 정책 ( 리멤버미 관련 , 리멤버미 체크시 30일 조건으로 변경. )
        Duration accessTtl  = rememberMe ? Duration.ofMinutes(30) : Duration.ofMinutes(15);
        Duration refreshTtl = rememberMe ? Duration.ofDays(30)    : Duration.ofDays(7);

        String accessToken = jwtTokenProvider.createAccessToken(user.getEmail(), roles, accessTtl);
        String refreshToken = jwtTokenProvider.createRefreshToken(user.getEmail() , refreshTtl);

        // 더한 후 시간도 변수화 함.
        LocalDateTime accessExp  = LocalDateTime.now().plus(accessTtl);
        LocalDateTime refreshExp = LocalDateTime.now().plus(refreshTtl);

        authTokenRepository.findByUsersAndProvider(user, provider)
                .ifPresentOrElse(token -> {
                    token.setAccessToken(accessToken);
                    token.setRefreshToken(refreshToken);
                    token.setAccessTokenExpiry(accessExp);
                    token.setRefreshTokenExpiry(refreshExp);
                    token.setRevoked(false);
                    authTokenRepository.save(token);
                }, () -> {
                    authTokenRepository.save(AuthToken.builder()
                            .users(user)
                            .provider(provider)
                            .accessToken(accessToken)
                            .refreshToken(refreshToken)
                            .accessTokenExpiry(accessExp)
                            .refreshTokenExpiry(refreshExp)
                            .revoked(false)
                            .build());
                });
        // 시간 계산 후 dto 반환
        long refreshMaxAgeSec = Duration.between(LocalDateTime.now(), refreshExp).getSeconds();


        // todo : 이슈 토큰
        //로그인 후 DB AuthToken.refreshTokenExpiry와 JWT의 exp를 비교.
        //브라우저의 Set-Cookie의 Max-Age가 refreshMaxAgeSec와 동일한지 확인.

        return new JwtTokensDTO(accessToken, refreshToken, refreshMaxAgeSec);
    }

    @Transactional
    public JwtTokensDTO refreshAccessToken(String refreshToken) {

        // 1. 토큰 정제 ( Bearer 가 있다면 제거, resolveBearer 활용 )
        String token = (refreshToken != null && refreshToken.startsWith("Bearer "))
                ? jwtTokenProvider.resolveBearer(refreshToken)
                : refreshToken;
        // 2. 토큰 유효성 검증
        if (token == null || !jwtTokenProvider.validate(token)) {
            throw new CustomException(ErrorCode.UNAUTHORIZED);
        }

        // 3. 사용자 조회

        String subject = jwtTokenProvider.getClaimSubject(token);
        List<UserWithRoleDTO> result = usersRepository.findUserWithRoles(subject);
        if (result.isEmpty()) throw new CustomException(ErrorCode.NOT_FOUND);
        Users user = result.get(0).user();

        // 4. AuthToken 조회 및 검증
        AuthToken authToken = authTokenRepository.findAllByUsers(user).stream()
                .filter(t -> !t.getRevoked() && token.equals(t.getRefreshToken()))
                .findFirst()
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHORIZED));

        if (authToken.getRefreshTokenExpiry() == null ||
                authToken.getRefreshTokenExpiry().isBefore(LocalDateTime.now())) {
            throw new CustomException(ErrorCode.UNAUTHORIZED);
        }

        // 5. 권한 추출 및 재발급

        List<String> roles = result.stream()
                .map(UserWithRoleDTO::roleCode)
                .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
                .distinct()
                .toList();

        Duration accessTtl = Duration.ofMinutes(15);
        String newAccessToken = jwtTokenProvider.createAccessToken(subject, roles, accessTtl);
        LocalDateTime accessExpiry = LocalDateTime.now().plus(accessTtl);
        authToken.setAccessToken(newAccessToken);
        authToken.setAccessTokenExpiry(accessExpiry);

        // 7. Refresh Token 조건부 재발급 ( 회전 정책 , 만료일기준 3일로 설정할것 )
        boolean shouldRotateRefresh = authToken.getRefreshTokenExpiry()
                .isBefore(LocalDateTime.now().plusDays(3));

        String newRefreshToken = token;
        LocalDateTime refreshExpiry = authToken.getRefreshTokenExpiry();

        if (shouldRotateRefresh) {
            /* 새 리프레시 토큰 발급 */
            newRefreshToken = jwtTokenProvider.createRefreshToken(subject);
            Claims refreshClaims = jwtTokenProvider.getClaims(newRefreshToken);
            refreshExpiry = LocalDateTime.ofInstant(
                    refreshClaims.getExpiration().toInstant(), ZoneId.systemDefault()
            );

            authToken.setRefreshToken(newRefreshToken);
            authToken.setRefreshTokenExpiry(refreshExpiry);
        }

        // 8. 저장
        authTokenRepository.save(authToken);

        long refreshMaxAgeSec = Duration.between(LocalDateTime.now(), refreshExpiry).getSeconds();

        // 9. 반환
        return JwtTokensDTO.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .refreshMaxAgeSec(refreshMaxAgeSec)
                .build();
    }


    public JwtTokensDTO getTokensByUser(Users user) {
        Optional<AuthToken> authToken = authTokenRepository.findByUsers(user);
        return authToken.map(token -> JwtTokensDTO.builder()
                .accessToken(token.getAccessToken())
                .refreshToken(token.getRefreshToken())
                .build()).orElse(null);
    }
}