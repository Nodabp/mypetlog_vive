import axios from "axios";
import { API_SERVER_HOST } from "../apiSource.js";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const reviewPrefix = `${API_SERVER_HOST}/api/shop/reviews`;
const reviewFilePrefix = `${API_SERVER_HOST}/api/review-files`;

function reviewResult(data, requireReview = false) {
    if (data?.success !== true || (requireReview && (!Number.isSafeInteger(data.data?.reviewId) || data.data.reviewId <= 0))) {
        throw new Error(typeof data?.message === 'string' ? data.message : '리뷰 요청을 완료하지 못했습니다.');
    }
    return data;
}

export const updateReview = async (reviewId, userId, reviewData) => {
    const res = await axios.put(`${reviewPrefix}/${reviewId}`, reviewData, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params: { userId },
    });
    return reviewResult(res.data, true);
};

export const deleteReview = async (reviewId, userId) => {
    const res = await axios.delete(`${reviewPrefix}/${reviewId}`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params: { userId },
    });
    return reviewResult(res.data);
};

export const createReview = async (reviewData) => {
    const res = await axios.post(`${reviewPrefix}`, reviewData, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return reviewResult(res.data, true);
};

export const getUserReviews = async (userId, page, size, sortBy, asc) => {
    const res = await axios.get(`${reviewPrefix}/user/${userId}`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params: { page, size, sortBy, asc },
    });
    return res.data;
};

export const getProductReviews = async (productId, params) => {
    const res = await axios.get(`${reviewPrefix}/product/${productId}`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params,
    });
    return res.data;
};

export const getProductReviewSearch = async (data) => {
    const res = await axios.post(`${reviewPrefix}/product/search`, data, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const postReviewFile = async (reviewId, file) => {
    if (!file || !(file instanceof File)) {
        throw new Error('유효한 이미지 파일이 필요합니다.');
    }

    const formData = new FormData();
    formData.append("file", file);

    try {
        const res = await axios.post(`${reviewFilePrefix}/${reviewId}`, formData, {
            headers: {
                Authorization: `Bearer ${getAccessToken()}`,
            },
            withCredentials: true,
        });
        return reviewResult(res.data, true);
    } catch (err) {
        console.error("파일 업로드 실패:", err.response?.data || err.message);
        throw err;
    }
};
