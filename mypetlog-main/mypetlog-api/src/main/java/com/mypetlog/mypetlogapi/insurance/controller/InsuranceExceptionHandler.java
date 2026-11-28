package com.mypetlog.mypetlogapi.insurance.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Same status mapping as the pet controllers: 401/403/404 from the ownership check, 400 for a malformed id. */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = InsuranceRecommendationController.class)
public class InsuranceExceptionHandler {
    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ApiResponse<Void>> failure(CustomException exception) {
        var error = exception.getErrorCode();
        return ResponseEntity.status(error.getStatus()).body(ApiResponse.error(error));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> invalid(Exception ignored) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ErrorCode.INVALID_INPUT));
    }
}
