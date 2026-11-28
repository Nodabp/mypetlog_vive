import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";
import {getPetByPetId} from "../petApi/PetApi.jsx";

// 개발용 mock 스위치. 실 API 경로는 그대로 유지된다.
const USE_MOCK = import.meta.env.VITE_INSURANCE_MOCK === "true";

// GET /api/user/pets/{petId}/insurance-recommendations → ApiResponse.data
// useHealthHistory=true: 서버가 본인 반려동물의 진료 기록에서 도출한 태그를 반영한다(기본 false, 원문은 응답에 없다).
export async function getInsuranceRecommendation(petId, useHealthHistory = false) {
    if (USE_MOCK) {
        const {mockInsuranceRecommendation} = await import("./insuranceMock.js");
        return mockInsuranceRecommendation(petId, useHealthHistory);
    }
    const res = await axios.get(`${API_SERVER_HOST}/api/user/pets/${encodeURIComponent(petId)}/insurance-recommendations`, {
        params: {useHealthHistory},
        headers: {"Content-Type": "application/json", Authorization: `Bearer ${getAccessToken()}`},
        withCredentials: true,
    });
    if (res.data?.success === false) throw new Error(res.data.message || "보험 추천 요청 실패");
    const data = res.data?.data;
    if (!data || !Array.isArray(data.coverageNeeds) || !Array.isArray(data.products)) throw new Error("보험 추천 응답 형식 오류");
    return data;
}

// 반려동물의 품종 스냅샷(breedId, breedName) 조회용
export async function getInsurancePetProfile(petId) {
    if (USE_MOCK) {
        const {mockPetProfile} = await import("./insuranceMock.js");
        return mockPetProfile(petId);
    }
    const res = await getPetByPetId(petId);
    return res?.data ?? null;
}

// GET /api/insurance/products/{productId}/reviews?breedId=&page=&size= → ApiResponse.data
export async function getProductReviews(productId, {breedId, page = 0, size = 5} = {}) {
    if (USE_MOCK) {
        const {mockProductReviews} = await import("./insuranceMock.js");
        return mockProductReviews(productId, {breedId, page, size});
    }
    const params = {page, size};
    if (breedId != null) params.breedId = breedId;
    const res = await axios.get(`${API_SERVER_HOST}/api/insurance/products/${encodeURIComponent(productId)}/reviews`, {
        params,
        headers: {"Content-Type": "application/json"},
        withCredentials: true,
    });
    if (res.data?.success === false) throw new Error(res.data.message || "보험 후기 조회 실패");
    const data = res.data?.data;
    if (!data || !data.summary || !Array.isArray(data.reviews)) throw new Error("보험 후기 응답 형식 오류");
    return data;
}

// POST /api/user/pets/{petId}/insurance-reviews → ApiResponse.data
export async function createInsuranceReview(petId, payload) {
    if (USE_MOCK) {
        const {mockCreateInsuranceReview} = await import("./insuranceMock.js");
        return mockCreateInsuranceReview(petId, payload);
    }
    const res = await axios.post(`${API_SERVER_HOST}/api/user/pets/${encodeURIComponent(petId)}/insurance-reviews`, payload, {
        headers: {"Content-Type": "application/json", Authorization: `Bearer ${getAccessToken()}`},
        withCredentials: true,
    });
    if (res.data?.success === false) throw new Error(res.data.message || "보험 후기 등록 실패");
    return res.data?.data;
}

// ---- 내 보험(이미 가진 보험) 등록: /api/user/pets/{petId}/insurance-policies ----
const policiesUrl = (petId) => `${API_SERVER_HOST}/api/user/pets/${encodeURIComponent(petId)}/insurance-policies`;
const authConfig = () => ({
    headers: {"Content-Type": "application/json", Authorization: `Bearer ${getAccessToken()}`},
    withCredentials: true,
});

// GET → {policies, coverageOptions, productOptions}
export async function getInsurancePolicies(petId) {
    if (USE_MOCK) {
        const {mockInsurancePolicies} = await import("./insuranceMock.js");
        return mockInsurancePolicies(petId);
    }
    const res = await axios.get(policiesUrl(petId), authConfig());
    if (res.data?.success === false) throw new Error(res.data.message || "등록한 보험 조회 실패");
    const data = res.data?.data;
    if (!data || !Array.isArray(data.policies)) throw new Error("등록한 보험 응답 형식 오류");
    return data;
}

// payload: {productId} 또는 {insurerName, productName}, + {startDate: "YYYY-MM-DD", coverageCodes: [..]}
export async function createInsurancePolicy(petId, payload) {
    if (USE_MOCK) {
        const {mockSavePolicy} = await import("./insuranceMock.js");
        return mockSavePolicy(petId, null, payload);
    }
    const res = await axios.post(policiesUrl(petId), payload, authConfig());
    if (res.data?.success === false) throw new Error(res.data.message || "보험 등록 실패");
    return res.data?.data;
}

export async function updateInsurancePolicy(petId, policyId, payload) {
    if (USE_MOCK) {
        const {mockSavePolicy} = await import("./insuranceMock.js");
        return mockSavePolicy(petId, policyId, payload);
    }
    const res = await axios.put(`${policiesUrl(petId)}/${encodeURIComponent(policyId)}`, payload, authConfig());
    if (res.data?.success === false) throw new Error(res.data.message || "보험 수정 실패");
    return res.data?.data;
}

export async function endInsurancePolicy(petId, policyId) {
    if (USE_MOCK) {
        const {mockEndPolicy} = await import("./insuranceMock.js");
        return mockEndPolicy(petId, policyId);
    }
    const res = await axios.post(`${policiesUrl(petId)}/${encodeURIComponent(policyId)}/end`, null, authConfig());
    if (res.data?.success === false) throw new Error(res.data.message || "보험 종료 실패");
    return res.data?.data;
}
