package com.mypetlog.mypetlogadmin.global.common;

import com.mypetlog.common.core.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor // 올 아규먼츠 달지 마시오...
public class AdminResponse<T> {

    private final boolean success;

    private final T data;

    private final String message;

    public static <T> AdminResponse<T> success(T data) {
        return new AdminResponse<>(true, data, null);
    }
    public static <T> AdminResponse<T> success(T data, String message) {
        return new AdminResponse<>(true, data, message);
    }

    public static <T> AdminResponse<T> error(ErrorCode errorCode) { // 일반 에러코드용
        return new AdminResponse<>(false, null, errorCode.getMessage());
    }

    public static <T> AdminResponse<T> error(ErrorCode errorCode, String customMessage) { // 메세지 더 내려줄때
        return new AdminResponse<>(false, null, customMessage != null ? customMessage : errorCode.getMessage());
    }
}