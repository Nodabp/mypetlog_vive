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
    const needList = useHealthHistory
        ? needs.map(n => n.code === "SKIN" ? {...n, importance: "HIGH"} : n) : needs;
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
        coverageGap: mockCoverageGap(needList),
    };
}

const mockCoverages = [
    {id: 1, code: "PATELLA", name: "슬개골 탈구"},
    {id: 2, code: "SKIN", name: "피부 질환"},
    {id: 3, code: "DENTAL", name: "치과 치료"},
    {id: 4, code: "SURGERY", name: "수술비"},
];

const mockReviewsStore = [
    {
        reviewId: 101, productId: 10, authorNickname: "민지집사", breedId: 1, breedName: "말티즈",
        ageBand: "PUPPY", rating: 4, claimStatus: "PAID", claimCoverageItemId: 1,
        claimCoverageCode: "PATELLA", claimCoverageName: "슬개골 탈구",
        content: "공시 요약서와 실제 청구 서류 기준을 미리 확인해 두어 슬개골 진료 후 서류 제출에 참고가 되었습니다.",
        createdAt: "2026-11-20T10:00:00",
    },
    {
        reviewId: 102, productId: 10, authorNickname: "하은하우스", breedId: 1, breedName: "말티즈",
        ageBand: "ADULT", rating: 5, claimStatus: "PARTIAL", claimCoverageItemId: 4,
        claimCoverageCode: "SURGERY", claimCoverageName: "수술비",
        content: "자기부담금과 공제 항목이 약관 기준대로 적용되어 일부 지급으로 정산되었습니다.",
        createdAt: "2026-11-22T14:30:00",
    },
];

export async function mockPetProfile(petId) {
    await delay(100);
    return {id: Number(petId), breedId: 1, breedName: "말티즈"};
}

export async function mockProductReviews(productId, {breedId, page = 0, size = 5} = {}) {
    await delay(200);
    const pid = Number(productId);
    const filtered = mockReviewsStore.filter(r => r.productId === pid && (breedId == null || r.breedId === Number(breedId)));
    const totalCount = filtered.length;
    const averageRating = totalCount ? Math.round((filtered.reduce((s, r) => s + r.rating, 0) / totalCount) * 10) / 10 : null;
    const claimStatusCounts = {NONE: 0, PAID: 0, PARTIAL: 0, DENIED: 0};
    const paidMap = new Map();
    for (const r of filtered) {
        claimStatusCounts[r.claimStatus] = (claimStatusCounts[r.claimStatus] || 0) + 1;
        if ((r.claimStatus === "PAID" || r.claimStatus === "PARTIAL") && r.claimCoverageItemId) {
            const cur = paidMap.get(r.claimCoverageItemId) || {
                coverageItemId: r.claimCoverageItemId, coverageCode: r.claimCoverageCode, coverageName: r.claimCoverageName, count: 0,
            };
            cur.count += 1;
            paidMap.set(r.claimCoverageItemId, cur);
        }
    }
    const start = page * size;
    const slice = filtered.slice(start, start + size);
    const totalPages = Math.ceil(totalCount / size);
    return {
        productId: pid,
        breedId: breedId ?? null,
        summary: {totalCount, averageRating, claimStatusCounts, coveragePaidCounts: [...paidMap.values()]},
        reviews: slice,
        availableCoverageItems: mockCoverages,
        page,
        size,
        totalElements: totalCount,
        totalPages,
        hasNext: page + 1 < totalPages,
    };
}

export async function mockCreateInsuranceReview(petId, payload) {
    await delay(250);
    const cov = mockCoverages.find(c => c.id === Number(payload.claimCoverageItemId)) || null;
    const item = {
        reviewId: Date.now(),
        productId: Number(payload.productId),
        authorNickname: "내 계정",
        breedId: 1,
        breedName: "말티즈",
        ageBand: "ADULT",
        rating: Number(payload.rating),
        claimStatus: payload.claimStatus || "NONE",
        claimCoverageItemId: cov?.id ?? null,
        claimCoverageCode: cov?.code ?? null,
        claimCoverageName: cov?.name ?? null,
        content: payload.content || null,
        createdAt: new Date().toISOString().slice(0, 19),
    };
    mockReviewsStore.unshift(item);
    return item;
}

// ---- 내 보험 mock: 메모리 저장소. 대기기간은 공시 상품만 알 수 있고 직접 입력한 보험은 알 수 없다. ----
const mockProductOptions = [
    {productId: 10, name: "든든케어 반려견 플랜 (가상)", providerName: "가상손해보험", coverageCodes: ["PATELLA", "SKIN"], waitingPeriodDays: 30},
    {productId: 11, name: "마음놓고 펫보장 (가상)", providerName: "예시화재", coverageCodes: ["PATELLA", "SURGERY"], waitingPeriodDays: null},
];
const mockPolicyStore = [];
let mockPolicySeq = 1;

const isoDay = (d) => d.toISOString().slice(0, 10);
const addDays = (day, n) => isoDay(new Date(new Date(`${day}T00:00:00Z`).getTime() + n * 86400000));

function mockPolicyView(p) {
    const option = p.productId ? mockProductOptions.find(o => o.productId === p.productId) : null;
    const active = p.status === "ACTIVE";
    const waitingEndsOn = active && option?.waitingPeriodDays != null ? addDays(p.startDate, option.waitingPeriodDays) : null;
    return {
        id: p.id, productId: p.productId, registeredProduct: !!option,
        insurerName: option ? option.providerName : p.insurerName, productName: option ? option.name : p.productName,
        status: p.status, startDate: p.startDate, endedOn: p.endedOn || null,
        coverages: p.codes.map(code => mockCoverages.find(c => c.code === code)).filter(Boolean).map(c => ({code: c.code, name: c.name})),
        waitingEndsOn, waitingUnknown: active && waitingEndsOn == null, inWaitingPeriod: !!waitingEndsOn && waitingEndsOn > isoDay(new Date()),
    };
}

export async function mockInsurancePolicies() {
    await delay(200);
    return {
        policies: mockPolicyStore.map(mockPolicyView),
        coverageOptions: mockCoverages.map(c => ({code: c.code, name: c.name})),
        productOptions: mockProductOptions,
    };
}

export async function mockSavePolicy(petId, policyId, payload) {
    await delay(250);
    if (!payload.startDate || (!payload.productId && !payload.productName)) throw httpError(400);
    const option = payload.productId ? mockProductOptions.find(o => o.productId === Number(payload.productId)) : null;
    if (payload.productId && !option) throw httpError(400);
    const codes = payload.coverageCodes ?? option?.coverageCodes ?? [];
    if (policyId == null) {
        const created = {id: mockPolicySeq++, productId: option?.productId ?? null, insurerName: payload.insurerName ?? null,
            productName: payload.productName ?? null, startDate: payload.startDate, status: "ACTIVE", codes};
        mockPolicyStore.push(created);
        return mockPolicyView(created);
    }
    const found = mockPolicyStore.find(p => p.id === Number(policyId));
    if (!found) throw httpError(404);
    if (found.status !== "ACTIVE") throw httpError(409);
    Object.assign(found, {productId: option?.productId ?? null, insurerName: payload.insurerName ?? null,
        productName: payload.productName ?? null, startDate: payload.startDate, codes});
    return mockPolicyView(found);
}

export async function mockEndPolicy(petId, policyId) {
    await delay(200);
    const found = mockPolicyStore.find(p => p.id === Number(policyId));
    if (!found) throw httpError(404);
    if (found.status !== "ACTIVE") throw httpError(409);
    found.status = "ENDED";
    found.endedOn = isoDay(new Date());
    return mockPolicyView(found);
}

// 추천 응답의 coverageGap: 필요 보장 항목 중 유지 중인 보험이 포함하지 않는 항목(규칙 기반).
export function mockCoverageGap(needList) {
    const active = mockPolicyStore.filter(p => p.status === "ACTIVE").map(mockPolicyView);
    if (!active.length) return {hasActivePolicy: false, items: [], uncoveredCount: 0, waitingCount: 0, waitingUnknown: false, note: null};
    const today = isoDay(new Date());
    const items = needList.map(n => {
        const covering = active.filter(p => p.coverages.some(c => c.code === n.code));
        let status = "UNCOVERED", waitingEndsOn = null, waitingUnknown = false;
        if (covering.length) {
            if (covering.some(p => p.waitingEndsOn != null && p.waitingEndsOn <= today)) status = "COVERED";
            else if (covering.some(p => p.waitingEndsOn == null)) {status = "COVERED"; waitingUnknown = true;}
            else {status = "WAITING"; waitingEndsOn = covering.map(p => p.waitingEndsOn).sort()[0];}
        }
        return {code: n.code, name: n.name, importance: n.importance, status, waitingEndsOn, waitingUnknown};
    });
    return {hasActivePolicy: true, items, uncoveredCount: items.filter(i => i.status === "UNCOVERED").length,
        waitingCount: items.filter(i => i.status === "WAITING").length, waitingUnknown: items.some(i => i.waitingUnknown),
        note: "등록한 보험의 보장 항목 기준이며, 약관의 면책·한도·감액 조건은 반영하지 않았습니다."};
}
