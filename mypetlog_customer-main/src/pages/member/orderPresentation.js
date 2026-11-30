export function canonicalOrderId(value) {
    if (typeof value === "number" && !Number.isSafeInteger(value)) return null;
    const text = String(value ?? "").replace(/^mypetlog1234567890_/, "");
    return /^[1-9][0-9]{0,18}$/.test(text) && BigInt(text) <= 9223372036854775807n ? text : null;
}

export function orderDetailPath(value) {
    const id = canonicalOrderId(value);
    return id ? `/mypage/orders/${id}` : "/mypage/orders";
}

export function orderLoginReturnPath(value) {
    if (typeof value !== "string") return "/";
    const match = /^\/mypage\/orders(?:\/([1-9][0-9]*))?(?:\?page=([1-9][0-9]{0,5}))?$/.exec(value);
    return match && (!match[1] || canonicalOrderId(match[1])) ? value : "/";
}

export function orderAmount(order) {
    if (typeof order?.totalAmount === "number" && !Number.isSafeInteger(order.totalAmount)) return "금액 확인 필요";
    if (order?.totalAmount == null || !/^(0|[1-9][0-9]*)(\.0+)?$/.test(String(order.totalAmount)) || order.currency !== "KRW") return "금액 확인 필요";
    return `${BigInt(String(order.totalAmount).split(".")[0]).toLocaleString("ko-KR")}원`;
}

export function orderTimestamp(value) {
    // LocalDateTime has no offset. Preserve the server's recorded wall time rather than inventing a timezone.
    return /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/.test(value ?? "") ? value.slice(0, 16).replace("T", " ") : "기록 시각 없음";
}

const ORDER_STATUS_LABELS = Object.freeze({
    CREATED:"결제 대기", PAID:"결제 완료", PACKING:"배송 준비 중", SHIPPED:"배송 중",
    DELIVERED:"배송 완료", CANCELED:"취소", REFUNDED:"환불 완료",
});

export function orderStatus(value) {
    return typeof value === "string" && Object.hasOwn(ORDER_STATUS_LABELS, value) ? ORDER_STATUS_LABELS[value] : "상태 확인 필요";
}

// The server rejects customer cancellation from PACKING onward; mirror that so the button never invites a 409.
const CUSTOMER_CANCELABLE = new Set(["CREATED", "PAID"]);
const CANCEL_LOCKED = new Set(["PACKING", "SHIPPED", "DELIVERED"]);

/** "cancelable" shows the cancel button, "contact-support" shows the support notice, "none" shows neither. */
export function orderCancelAvailability(status) {
    if (CUSTOMER_CANCELABLE.has(status)) return "cancelable";
    if (CANCEL_LOCKED.has(status)) return "contact-support";
    return "none";
}

export const CANCEL_LOCKED_NOTICE = "배송 준비가 시작되어 직접 취소할 수 없습니다. 고객센터로 문의해 주세요.";

function nonBlank(value) {
    return typeof value === "string" && value.trim() ? value.trim() : null;
}

/** Shipment rows to display; empty until the order ships (all four fields are null before that). */
export function orderShipment(order) {
    const courier = nonBlank(order?.courier), trackingNumber = nonBlank(order?.trackingNumber);
    const rows = [];
    if (courier || trackingNumber) rows.push({label:"택배사 · 송장번호", value:[courier, trackingNumber].filter(Boolean).join(" · ")});
    if (nonBlank(order?.shippedAt)) rows.push({label:"발송일", value:orderTimestamp(order.shippedAt)});
    if (nonBlank(order?.deliveredAt)) rows.push({label:"배송완료일", value:orderTimestamp(order.deliveredAt)});
    return rows;
}

const CANCEL_ERROR_FALLBACK = Object.freeze({
    REFUND_PROCESSING:"취소를 처리하고 있습니다. 잠시 후 주문 상태를 다시 확인해 주세요.",
    CANCELLATION_REVIEW_REQUIRED:"결제사 취소 결과를 확인하고 있습니다. 확인이 끝나면 주문 상태에 반영됩니다.",
    REFUND_FAILED:"결제사에서 취소가 거절되었습니다. 고객센터로 문의해 주세요.",
    PAYMENT_PROVIDER_UNAVAILABLE:"결제사 연결이 원활하지 않습니다. 잠시 후 다시 시도해 주세요.",
});

/**
 * ApiResponse.error bodies are {success:false, data:null, message} with no error code, so the server message wins.
 * A `code` field (should a body ever add one) or the HTTP status is used only when no message arrived.
 */
export function cancelErrorMessage(error) {
    const response = error?.response;
    const body = response?.data;
    const message = nonBlank(body?.message);
    if (message) return message;
    const code = typeof body?.code === "string" ? body.code : null;
    if (code && Object.hasOwn(CANCEL_ERROR_FALLBACK, code)) return CANCEL_ERROR_FALLBACK[code];
    const status = response?.status;
    if (status === 503) return CANCEL_ERROR_FALLBACK.PAYMENT_PROVIDER_UNAVAILABLE;
    if (status === 409) return "현재 주문 상태에서는 취소를 진행할 수 없습니다. 주문 상태를 다시 확인해 주세요.";
    if (status === 401) return "로그인이 필요합니다.";
    if (status === 403) return "이 주문을 취소할 수 없습니다.";
    if (!response) return "취소 결과를 확인하지 못했습니다. 주문 상태를 다시 확인해 주세요.";
    return "주문을 취소하지 못했습니다. 잠시 후 주문 상태를 다시 확인해 주세요.";
}
