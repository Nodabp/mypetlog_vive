package com.mypetlog.mypetlogapi.login.jwt;

import com.mypetlog.common.core.security.JwtTokenProvider;
import com.mypetlog.mypetlogapi.login.security.CustomUserDetailsService;
import com.mypetlog.mypetlogapi.login.security.handler.Custom401Handler;
import org.springframework.security.authentication.BadCredentialsException;
import com.mypetlog.mypetlogapi.repository.loginRepository.AuthTokenAPIRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;

@Log4j2
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider provider;
    private final AuthTokenAPIRepository authTokenAPIRepository;
    private final CustomUserDetailsService userDetailsService;
    private final Custom401Handler unauthorizedHandler;


    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        log.debug("----------------- shouldNotFilter() -----------------");
        log.debug("request.getRequestURI() : {}", request.getRequestURI());
        String path = request.getRequestURI();
        return path.startsWith("/login/oauth2/")
                || path.startsWith("/oauth2/")
                || path.startsWith("/api/oauth/")
                || path.startsWith("/logout/")
                || path.equals("/api/auth/refresh")
                || path.equals("/api/auth/refresh2")
                || path.equals("/api/auth/logout")
                || path.equals("/api/signup")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/swagger-ui")
                || path.equals("/swagger-ui.html")
                || path.startsWith("/swagger-resources")
                || path.startsWith("/webjars/")
                ;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        log.info("----------------- doFilterInternal(JwtAuthenticationFilter) -------------------- ");


        String path = request.getRequestURI();
        if (path.equals("/api/auth/logout") || path.equals("/api/auth/login")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = provider.resolveBearer(request.getHeader(HttpHeaders.AUTHORIZATION));

        if (token != null && !provider.validate(token)) {
            rejectBearer(request, response);
            return;
        }
        if (token != null) {

            String username = provider.getSubject(token);
            log.info("JWT subject(email) : {}", username);

            List<String> roles = provider.getRoles(token);

            log.info("principal = {} , roles = {}", username, roles);

            var authToken = authTokenAPIRepository.findByAccessToken(token)
                    .filter(t -> !t.getRevoked());
            if (authToken.isEmpty()) {
                rejectBearer(request, response);
                return;
            }


            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities()
                    );

            SecurityContextHolder.getContext().setAuthentication(auth);
            log.info("Authentication set: {}", SecurityContextHolder.getContext().getAuthentication());

        }

        filterChain.doFilter(request, response);
    }

    private void rejectBearer(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // An explicitly supplied bad bearer must not fall back to a session principal.
        SecurityContextHolder.clearContext();
        unauthorizedHandler.commence(request, response, new BadCredentialsException("Invalid bearer"));
    }
}
