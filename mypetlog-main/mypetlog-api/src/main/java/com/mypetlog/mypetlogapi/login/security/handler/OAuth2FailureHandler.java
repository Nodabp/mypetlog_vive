package com.mypetlog.mypetlogapi.login.security.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

@Log4j2
@Component
public class OAuth2FailureHandler implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(HttpServletRequest req,
                                        HttpServletResponse res,
                                        AuthenticationException ex) throws IOException {
        log.warn("OAuth2 authentication failed: {}", ex.getMessage());

        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        res.setContentType("application/json;charset=UTF-8");

        // GlobalExceptionHandler와 동일한 ApiResponse 포맷
        ApiResponse<Void> apiResponse = ApiResponse.error(ErrorCode.UNAUTHORIZED);
        new ObjectMapper().writeValue(res.getWriter(), apiResponse);
    }
}
