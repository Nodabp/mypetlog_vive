package com.mypetlog.common.core.error;

import com.mypetlog.common.core.api.ApiResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@Log4j2
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CustomException.class)
    public ApiResponse<Void> handleCustomException(CustomException e) {
        return ApiResponse.error(e.getErrorCode());
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleException(Exception e) {
        log.error("Unhandled exception", e);
        return ApiResponse.error(ErrorCode.INTERNAL_ERROR);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ApiResponse<String> handleMaxSizeException(MaxUploadSizeExceededException e) {
        long limitMb = e.getMaxUploadSize() / (1024 * 1024);
        String msg = "업로드 허용 용량(" + limitMb + "MB)을 초과했습니다.";
        return ApiResponse.error(ErrorCode.FILE_UPLOAD_LIMIT_EXCEEDED, msg);
    }
}
