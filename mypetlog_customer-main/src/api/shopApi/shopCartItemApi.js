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
    return res.data;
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