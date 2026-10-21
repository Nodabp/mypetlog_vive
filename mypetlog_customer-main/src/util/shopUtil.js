export const shopUtil = (obj, pathArr, fallback) => {
    /* 공용 파서 (wrapper/비래핑 모두 대응) */
    for (const p of pathArr) {
        const v = p.split(".").reduce((o, k) => (o ? o[k] : undefined), obj);
        if (v !== undefined && v !== null) return v;
    }
    return fallback;
};

export function normalizeReviews(r) {
    const rawList = shopUtil(r, ["data.content", "content", "data.data.content"], []);
    return (rawList || []).map((rv) => {
        const review = rv.review || {}; // 내부 review 객체
        return {
            id: review.reviewId ?? rv.id,
            user: rv.reviewerNickname ?? "익명",
            rating: review.rating ?? 0,
            comment: review.content ?? "",
            date: (review.createdAt || "").slice(0, 10),
            image: review.imageUrl ?? null,
        };
    });
}
