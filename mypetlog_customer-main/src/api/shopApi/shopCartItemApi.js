import { API_SERVER_HOST } from "../apiSource.js";
import axios from "axios";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const cartPrefix = `${API_SERVER_HOST}/api/shop/cart`;

export const addToCart = async (data) => {
    const res = await axios.post(`${cartPrefix}/add`, data, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const getCartItems = async (userId) => {
    const res = await axios.get(`${cartPrefix}/${userId}`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const removeAllFromCart = async (userId) => {
    const res = await axios.delete(`${cartPrefix}/${userId}/remove`, {
        data: {
            userId: userId,
            productId: null,
        },
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    const summary = res.data;
    if (summary?.success === false || !Array.isArray(summary?.items) ||
        !Number.isSafeInteger(summary.totalQuantity) || summary.totalQuantity < 0 ||
        summary.totalAmount?.currency !== 'KRW' ||
        !Number.isSafeInteger(summary.totalAmount?.amount) || summary.totalAmount.amount < 0) {
        throw new Error('장바구니 비우기 결과를 확인하지 못했습니다.');
    }
    return {success:true, data:summary};
};

export const modifyToCart = async (data) => {
    const res = await axios.put(`${cartPrefix}`, data, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const removeOneFromCart = async (cartId) => {
    const res = await axios.delete(`${cartPrefix}/remove`, {
        params: { cartId },
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};
