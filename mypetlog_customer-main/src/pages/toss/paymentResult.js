export function paymentFailurePath(data) {
    const params = new URLSearchParams({
        message: data?.message || "결제 결과를 확인하지 못했습니다. 결제 내역 확인 후 문의해 주세요.",
    });
    if (data?.code) params.set("code", String(data.code));
    return `/toss/fail?${params.toString()}`;
}
