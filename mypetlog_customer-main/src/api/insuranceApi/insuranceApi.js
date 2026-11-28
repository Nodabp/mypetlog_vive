import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

// 개발용 mock 스위치. 실 API 경로는 그대로 유지된다.
const USE_MOCK = import.meta.env.VITE_INSURANCE_MOCK === "true";

// GET /api/user/pets/{petId}/insurance-recommendations → ApiResponse.data
export async function getInsuranceRecommendation(petId) {
    if (USE_MOCK) {
        const {mockInsuranceRecommendation} = await import("./insuranceMock.js");
        return mockInsuranceRecommendation(petId);
    }
    const res = await axios.get(`${API_SERVER_HOST}/api/user/pets/${encodeURIComponent(petId)}/insurance-recommendations`, {
        headers: {"Content-Type": "application/json", Authorization: `Bearer ${getAccessToken()}`},
        withCredentials: true,
    });
    if (res.data?.success === false) throw new Error(res.data.message || "보험 추천 요청 실패");
    const data = res.data?.data;
    if (!data || !Array.isArray(data.coverageNeeds) || !Array.isArray(data.products)) throw new Error("보험 추천 응답 형식 오류");
    return data;
}
