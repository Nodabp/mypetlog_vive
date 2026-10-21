import axios from "axios";
import { API_SERVER_HOST } from "../apiSource.js";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const orderPrefix = `${API_SERVER_HOST}/api/shop/orders`;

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