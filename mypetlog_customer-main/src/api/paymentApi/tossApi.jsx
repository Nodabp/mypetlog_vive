import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";


const prefix = `${API_SERVER_HOST}/api/payment`

export async function confirmPayment(data, status) {
    try {
        const response = await fetch(`${prefix}/confirm`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                Authorization: `Bearer ${getAccessToken()}`,
            },
            credentials: "include", // fetch에서는 withCredentials 대신 credentials 사용 !!
            body: JSON.stringify({ ...data, orderStatus: status }),
        });
        const json = await response.json();
        return { ok: response.ok, data: json };
    } catch {
        return { ok: false, data: {
            message: "결제 결과를 확인하지 못했습니다. 결제 내역 확인 후 문의해 주세요.",
            code: "PAYMENT_REVIEW_REQUIRED",
        } };
    }
}

export const getAmount = async (orderId) => {
    const res = await axios.get(`${prefix}/${orderId}/amount`,{
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
}
