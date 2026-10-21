import { API_SERVER_HOST } from "../apiSource.js";
import axios from "axios";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const orderItemPrefix = `${API_SERVER_HOST}/api/order/items`;

export const payOrder = async (orderId, paymentData) => {
    const res = await axios.post(`${orderItemPrefix}/${orderId}/pay`, paymentData, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const cancelOrder = async (orderId) => {
    const res = await axios.post(`${orderItemPrefix}/${orderId}/cancel`, null, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const createOrder = async (userId, orderData) => {
    const res = await axios.post(`${orderItemPrefix}/create`, orderData, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params: { userId },
    });
    return res.data;
};