import { API_SERVER_HOST } from "../apiSource.js";
import axios from "axios";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const couponPrefix = `${API_SERVER_HOST}/api/user/coupons`;

export const applyCoupon = async (couponIssueId) => {
    const res = await axios.post(`${couponPrefix}/${couponIssueId}/apply`, null, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const getDiscountPolicies = async () => {
    const res = await axios.get(`${couponPrefix}/discounts`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const getAvailableCoupons = async (userid) => {
    const res = await axios.get(`${couponPrefix}/available`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params: {
            userId: userid,
        },
    });
    return res.data;
};