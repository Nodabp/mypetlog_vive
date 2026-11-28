package com.mypetlog.mypetlogadmin.insurance.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import java.util.Map;

@Order(Ordered.HIGHEST_PRECEDENCE)
@ControllerAdvice(assignableTypes = {InsuranceAdminController.class, InsuranceReviewAdminController.class})
public class InsuranceExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    ModelAndView status(ResponseStatusException exception) {
        return error(exception.getStatusCode(), exception.getReason() == null ? "요청을 처리할 수 없습니다." : exception.getReason());
    }

    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class})
    ModelAndView binding(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "요청 값을 확인해 주세요.");
    }

    private ModelAndView error(HttpStatusCode status, String message) {
        return new ModelAndView("insurance/insurance-error", Map.of("errorStatus", status.value(), "errorMessage", message), status);
    }
}
