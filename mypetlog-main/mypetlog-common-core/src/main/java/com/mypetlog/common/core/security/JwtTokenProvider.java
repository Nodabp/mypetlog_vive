package com.mypetlog.common.core.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;


import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.List;

@Log4j2
@Component
public class JwtTokenProvider {

    @Value("${com.mypetlog.jwt.secret}")
    private String secret;

    @Value("${com.mypetlog.jwt.access-minutes:15}")
    private long accessMinutes;

    @Value("${com.mypetlog.jwt.refresh-days:7}")
    private long refreshDays;

    // 캐싱된 키
    private SecretKey secretKey;

    @PostConstruct
    public void init() {
        this.secretKey = buildKey(secret);
    }

    private SecretKey buildKey(String secret) {
        try {
            // Base64로 디코딩 시도
            byte[] keyBytes = Decoders.BASE64.decode(secret);
            return Keys.hmacShaKeyFor(keyBytes);
        } catch (IllegalArgumentException e) {
            // Base64가 아니면 UTF-8 바이트 그대로
            return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** 액세스 토큰 재발급  **/

    public String createAccessToken(String subject, List<String> roles) {
        /* 기본적인 로직 */
        log.info("------------------------------- Creating Access Token (default) -------------------------------");
        return createAccessToken(subject, roles, Duration.ofMinutes(accessMinutes));
    }

    public String createAccessToken(String subject, List<String> roles, Duration ttl) {
        /* 사용자 지정 만료(Duration)으로 AccessToken 생성 */
        log.info("----------------------- Creating Access Token (TTL={}m) -----------------------" , ttl.toMinutes());

        Date now = new Date();
        Date exp = new Date(now.getTime() + ttl.toMillis());

        return Jwts.builder()
                .subject(subject)
                .claim("roles", roles)
                .issuedAt(now)
                .expiration(exp)
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    /** 리프레시 토큰 재발급 **/

    public String createRefreshToken(String subject) {
        /* 기본적인 로직 */
        log.info("------------------------------ Creating Refresh Token(default) ------------------------------");
        return createRefreshToken(subject, Duration.ofDays(refreshDays));
    }

    public String createRefreshToken(String subject, Duration ttl) {
        log.info("Creating Refresh Token (TTL={}d)", ttl.toDays());

        Date now = new Date();
        Date exp = new Date(now.getTime() + ttl.toMillis());

        return Jwts.builder()
                .subject(subject)
                .issuedAt(now)
                .expiration(exp)
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    /** 유효성 검증 및 파싱 **/

    public boolean validate(String token) {
        log.info("------------------------------ Validating Access Token ------------------------------");

        try {
            Jwts.parser()
                    .clockSkewSeconds(30L) // 시계 오차 허용
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.error("------------ 토큰 유효성 검증 실패 ------------ : {}", e.getMessage());
            return false;
        }
    }

    public Claims getClaims(String token) {
        return Jwts.parser()                // 최신 io.jsonwebtoken 0.12.x 문법
                .clockSkewSeconds(30L)      // 허용 시간 오차
                .verifyWith(secretKey)      // 서명 키 지정
                .build()
                .parseSignedClaims(token)   // 토큰 파싱
                .getPayload();               // Claims 객체
    }

    public String getSubject(String token) {
        return getClaims(token).getSubject();
    }

    @SuppressWarnings("unchecked")
    public List<String> getRoles(String token) {
        List<String> roles = getClaims(token).get("roles", List.class);
        return roles != null ? roles : List.of();
    }

    public String getClaimSubject(String token) {
        return getClaims(token).getSubject();
    }


    /** 프로바이더형 유틸 , Bearer/Context Helpers **/

    public String resolveBearer(String authorizationHeader) {
        /* Authorization 헤더에서 Bearer 토큰 추출 */
        if (authorizationHeader == null) return null;
        String[] parts = authorizationHeader.trim().split("\\s+");
        if (parts.length == 2 && "Bearer".equalsIgnoreCase(parts[0])) {
            return parts[1];
        }
        return null;
    }

    public String resolveFromSecurityContext() {
        /*  SecurityContext에서 현재 인증 토큰 추출 */
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return null;
        return auth.getCredentials() != null ? auth.getCredentials().toString() : null;
    }
}