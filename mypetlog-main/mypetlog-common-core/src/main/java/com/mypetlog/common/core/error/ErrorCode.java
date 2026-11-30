package com.mypetlog.common.core.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    // 에러코드 1번 서버오류및 입력 검증 관련
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "잘못된 입력입니다."),
    ORDER_STATE_CONFLICT(HttpStatus.CONFLICT, "현재 주문 상태에서는 취소할 수 없습니다."),
    PAYMENT_REVIEW_REQUIRED(HttpStatus.CONFLICT, "결제 상태 확인이 필요합니다. 자동 재결제나 취소 대신 수동 확인을 요청해 주세요."),
    PAYMENT_PROCESSING(HttpStatus.CONFLICT, "결제 처리 중입니다. 잠시 후 상태를 다시 확인해 주세요."),
    REFUND_PROCESSING(HttpStatus.CONFLICT, "취소를 처리하고 있습니다. 잠시 후 주문 상태를 다시 확인해 주세요."),
    CANCELLATION_REVIEW_REQUIRED(HttpStatus.CONFLICT, "결제사 취소 결과를 확인하고 있습니다. 확인이 끝나면 주문 상태에 반영됩니다."),
    REFUND_FAILED(HttpStatus.CONFLICT, "결제사에서 취소가 거절되었습니다. 고객센터로 문의해 주세요."),
    PAYMENT_PROVIDER_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "결제사 연결이 원활하지 않습니다. 잠시 후 다시 시도해 주세요."),
    REFUND_REVIEW_REQUIRED(HttpStatus.CONFLICT, "포인트 내역 또는 잔액 확인이 필요해 자동 취소를 중단했습니다. 수동 확인이 필요합니다."),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "파일을 찾을 수 없습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),
    INVALID_OPTION_JSON(HttpStatus.BAD_REQUEST, "옵션 JSON 형식이 올바르지 않습니다."),
    DATA_NOT_FOUND(HttpStatus.NOT_FOUND, "데이터를 찾을 수 없습니다."),


    // 에러코드 2번 토큰 관련
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "토큰이 만료되었습니다."),
    EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증되지 않은 요청입니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND,"찾을 수 없습니다."),
    ROLE_NOT_FOUND(HttpStatus.NOT_FOUND, "기본 역할이 존재하지 않습니다."),

    // 에러코드 3번 파일 관련
    FILE_TOO_LARGE(HttpStatus.BAD_REQUEST, "파일 크기가 너무 큽니다."),
    FILE_UPLOAD_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "업로드 허용 용량을 초과했습니다."),
    INVALID_FILE_TYPE(HttpStatus.BAD_REQUEST, "지원하지 않는 파일 형식입니다."),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "파일이 존재하지 않습니다."),

    // 에러코드 4번 로그인 관련 추가
    UNAUTHORIZED_USER(HttpStatus.UNAUTHORIZED,"로그인되지 않은 사용자입니다."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND,"사용자를 찾을 수 없습니다."),
    INVALID_PASSWORD(HttpStatus.BAD_REQUEST, "비밀번호가 맞지 않습니다"),
    ADDRESS_NOT_FOUND(HttpStatus.NOT_FOUND,"주소를 찾을 수 없습니다"),

    // 에러코드 5번 샵 관련 추가
    CART_EMPTY(HttpStatus.BAD_REQUEST, "장바구니가 비어 있습니다."),
    INSUFFICIENT_STOCK(HttpStatus.BAD_REQUEST, "재고가 부족합니다."),
    CART_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "장바구니에 해당 상품이 없습니다."),
    PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."),
    DUPLICATE_REVIEW(HttpStatus.CONFLICT, " 이미 등록된 리뷰입니다."),
    REVIEW_NOT_ELIGIBLE(HttpStatus.CONFLICT, "배송 완료한 상품만 리뷰를 작성할 수 있습니다."),
    INSUFFICIENT_POINT(HttpStatus.BAD_REQUEST, "포인트가 부족합니다."),
    PRODUCT_OPTION_NOT_FOUND(HttpStatus.NOT_FOUND, "옵션을 찾을 수 없습니다."),
    PAYMENT_AMOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "가격이 틀립니다."),

    // 에러코드 6번 마켓(댓글/찜/거래) 관련 추가
    COMMENT_HAS_REPLIES(HttpStatus.CONFLICT, "답글이 있는 댓글은 삭제할 수 없습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다."),
    NO_PERMISSION(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    FAVORITE_NOT_FOUND(HttpStatus.NOT_FOUND, "찜 내역을 찾을 수 없습니다."),
    MARKET_STATE_CONFLICT(HttpStatus.CONFLICT, "중고거래 상태가 요청을 처리할 수 없습니다."),
    TRANSACTION_NOT_FOUND(HttpStatus.NOT_FOUND, "거래를 찾을 수 없습니다."),
    CHAT_ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "채팅방을 찾을 수 없습니다."),

    // 에러코드 7번 펫 관련 추가
    PET_NOT_FOUND(HttpStatus.NOT_FOUND, "반려동물을 찾을 수 없습니다."),
    INSURANCE_POLICY_NOT_FOUND(HttpStatus.NOT_FOUND, "등록한 보험을 찾을 수 없습니다."),
    INSURANCE_POLICY_STATE_CONFLICT(HttpStatus.CONFLICT, "이미 종료된 보험은 수정할 수 없습니다."),
    PET_BREED_NOT_FOUND(HttpStatus.NOT_FOUND, "품종을 찾을 수 없습니다."),

    // 에러코드 8번 보드 관련 추가
    BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "게시물을 찾을 수 없습니다."),

    // 에러코드 9 번 오더 관련 추가
    PAYMENT_FAIL(HttpStatus.BAD_REQUEST, "결제에 실패 하였습니다."),
    COUPON_NOT_FOUND(HttpStatus.NOT_FOUND, "쿠폰을 찾을 수 없습니다."),
    COUPON_UNAVAILABLE(HttpStatus.CONFLICT, "사용할 수 없는 쿠폰입니다."),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, "알 수 없는 오류가 발생했습니다."),
    ;


    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }
}
