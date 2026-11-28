// 개발용 mock. VITE_INSURANCE_MOCK=true 일 때만 사용된다. 보험사·상품명은 모두 가상이다.
// petId별 시나리오: 2=상품 없음, 3=404, 4=403, 5=출처 갱신 필요 포함, 6=500, 그 외=정상.
const delay = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

function httpError(status) {
    const error = new Error(`mock ${status}`);
    error.response = {status};
    return error;
}

const needs = [
    {code: "PATELLA", name: "슬개골 탈구", importance: "HIGH", reason: "소형견 품종 위험 태그"},
    {code: "SKIN", name: "피부 질환", importance: "MEDIUM", reason: "품종 위험 태그: 피부"},
    {code: "DENTAL", name: "치과 치료", importance: "LOW", reason: "나이 구간 일반 권장 항목"},
];

const products = [
    {productId: 10, name: "든든케어 반려견 플랜 (가상)", providerName: "가상손해보험", score: 82, matchedCoverageCodes: ["PATELLA", "SKIN"],
        monthlyPremiumFrom: {amount: 32000, currency: "KRW"}, coverageRatePercent: 70,
        sourceUrl: "https://example.com/mock/product-10", sourceCheckedAt: "2026-11-01", staleSource: false},
    {productId: 11, name: "마음놓고 펫보장 (가상)", providerName: "예시화재", score: 64, matchedCoverageCodes: ["PATELLA"],
        monthlyPremiumFrom: {amount: 27500, currency: "KRW"}, coverageRatePercent: 50,
        sourceUrl: "https://example.com/mock/product-11", sourceCheckedAt: "2026-03-02", staleSource: true},
];

export async function mockInsuranceRecommendation(petId, useHealthHistory = false) {
    await delay(400);
    const id = Number(petId);
    if (id === 3) throw httpError(404);
    if (id === 4) throw httpError(403);
    if (id === 6) throw httpError(500);
    const list = id === 2 ? [] : id === 5 ? products : products.slice(0, 1);
    return {
        petId: id, ruleVersion: "v1", generatedAt: "2026-11-28T10:00:00",
        disclaimer: "본 정보는 공시 자료 기반 참고용이며 보험 가입 권유가 아닙니다.",
        coverageNeeds: useHealthHistory
            ? needs.map(n => n.code === "SKIN" ? {...n, importance: "HIGH", reason: `${n.reason} · 최근 24개월 진료 기록 반영`, source: "HEALTH_HISTORY"} : {...n, source: "BREED"})
            : needs.map(n => ({...n, source: "BREED"})),
        products: list,
        explanation: {source: "FALLBACK", text: "소형견은 슬개골 질환 위험이 알려져 있어 슬개골 보장 여부를 우선 확인해 보세요. 피부 질환과 치과 치료는 보장 범위와 자기부담금을 비교해 보시길 권합니다."},
        healthHistory: useHealthHistory
            ? {requested: true, caution: true, cautionText: "최근 진료 기록이 있는 항목은 기왕증(가입 전에 있던 질환)으로 보아 보장에서 제외될 수 있습니다. 상품별 제외 조건은 보험사 공식 약관에서 확인해 주세요.",
                tags: [{code: "SKIN", label: "피부 질환", latestVisitMonth: "2026-10"}]}
            : {requested: false, caution: false, cautionText: null, tags: []},
    };
}
