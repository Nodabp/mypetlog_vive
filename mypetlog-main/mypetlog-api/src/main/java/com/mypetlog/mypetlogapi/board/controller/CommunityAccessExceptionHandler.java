package com.mypetlog.mypetlogapi.board.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.*;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes={BoardController.class,BoardCommentController.class,BoardLikeController.class,BoardFileController.class,com.mypetlog.mypetlogapi.file.FileApiController.class})
public class CommunityAccessExceptionHandler {
    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ApiResponse<Void>> failure(CustomException exception){
        var code=exception.getErrorCode();return ResponseEntity.status(code.getStatus()).body(ApiResponse.error(code));
    }
    @ExceptionHandler({BindException.class,HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,MethodArgumentTypeMismatchException.class,
            com.mypetlog.mypetlogapi.search.InvalidSearchSortException.class})
    public ResponseEntity<ApiResponse<Void>> invalid(Exception ignored){
        return ResponseEntity.badRequest().body(ApiResponse.error(ErrorCode.INVALID_INPUT));
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception ignored){
        return ResponseEntity.internalServerError().body(ApiResponse.error(ErrorCode.INTERNAL_ERROR));
    }
}
