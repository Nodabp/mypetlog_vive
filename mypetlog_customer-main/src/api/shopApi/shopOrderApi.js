import axios from "axios";
import { API_SERVER_HOST } from "../apiSource.js";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const orderPrefix = `${API_SERVER_HOST}/api/shop/orders`;

export const getOrder = async (orderId) => {
    const res = await axios.get(`${orderPrefix}/${orderId}`, {
        headers: { Authorization: `Bearer ${getAccessToken()}` },
        withCredentials: true,
    });
    if (!res.data?.success || !res.data.data || !Array.isArray(res.data.data.items)) throw new Error("Invalid order detail response");
    return res.data.data;
};

export const getOrderDetails = async (orderId) => {
    const res = await axios.get(`${orderPrefix}/${orderId}/items`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const getUserOrders = async (userId, params) => {
    const res = await axios.get(`${orderPrefix}/user/${userId}`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params,
    });
    return res.data;
};
