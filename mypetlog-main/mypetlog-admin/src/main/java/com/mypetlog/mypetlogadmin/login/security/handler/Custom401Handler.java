package com.mypetlog.mypetlogadmin.login.security.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Log4j2
@Component
public class Custom401Handler implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        log.info("-------UNAUTHORIZED----------");

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");

        // GlobalExceptionHandler와 동일한 포맷
        ApiResponse<Void> apiResponse = ApiResponse.error(ErrorCode.UNAUTHORIZED);
        new ObjectMapper().writeValue(response.getWriter(), apiResponse);
    }
}

