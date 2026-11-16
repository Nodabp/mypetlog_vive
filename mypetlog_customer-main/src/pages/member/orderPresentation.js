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

export function orderStatus(value) {
    return {CREATED:"주문 생성", PAID:"결제 완료", PACKING:"상품 준비 중", SHIPPED:"배송 중", DELIVERED:"배송 완료", CANCELED:"취소", REFUNDED:"환불"}[value] || "상태 확인 필요";
}
