package com.mypetlog.common.core.api;

import com.mypetlog.common.core.error.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor // 올 아규먼츠 달지 마시오...
public class ApiResponse<T> {

    @Schema(description = "요청 성공 여부", example = "true")
    private final boolean success;

    @Schema(description = "응답 데이터")
    private final T data;

    @Schema(description = "에러 메시지 또는 설명", example = "설명 또는 메세지")
    private final String message;

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, data, null);
    }
    public static <T> ApiResponse<T> success(T data, String message) {
        return new ApiResponse<>(true, data, message);
    }

    public static <T> ApiResponse<T> error(ErrorCode errorCode) { // 일반 에러코드용
        return new ApiResponse<>(false, null, errorCode.getMessage());
    }

    public static <T> ApiResponse<T> error(ErrorCode errorCode, String customMessage) { // 메세지 더 내려줄때
        return new ApiResponse<>(false, null, customMessage != null ? customMessage : errorCode.getMessage());
    }
}