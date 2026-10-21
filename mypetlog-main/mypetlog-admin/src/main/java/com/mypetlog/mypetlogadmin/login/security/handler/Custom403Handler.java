package com.mypetlog.mypetlogadmin.login.security.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.ErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Log4j2
@Component
public class Custom403Handler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException, ServletException {

        log.info("-------ACCESS DENIED----------");

        String contentType = request.getHeader("Content-Type");
        boolean jsonRequest = contentType != null && contentType.startsWith("application/json");
        log.info("isJSON: {}", jsonRequest);

        if (jsonRequest) {
            // JSON 형식 응답
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType("application/json;charset=UTF-8");

            ApiResponse<Void> apiResponse = ApiResponse.error(ErrorCode.UNAUTHORIZED);
            new ObjectMapper().writeValue(response.getWriter(), apiResponse);

        } else {
            // 일반 요청은 로그인 페이지로 리다이렉트
            response.sendRedirect("/login?error=ACCESS_DENIED");
        }
    }
}
