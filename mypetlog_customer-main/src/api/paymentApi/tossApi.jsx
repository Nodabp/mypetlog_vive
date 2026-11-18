import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";


const prefix = `${API_SERVER_HOST}/api/payment`

const confirmations = new Map();
export function confirmPayment(data, status) {
    const key = JSON.stringify([getAccessToken(), data.orderId, data.paymentKey, String(data.amount)]);
    if (confirmations.has(key)) return confirmations.get(key);
    const pending = sendConfirmation(data, status).finally(() => confirmations.delete(key));
    confirmations.set(key, pending);
    return pending;
}

async function sendConfirmation(data, status) {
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
        return { ok: response.ok && json.processed === true, data: json };
    } catch {
        return { ok: false, data: {
            message: "결제 결과를 확인하지 못했습니다. 결제 내역 확인 후 문의해 주세요.",
            code: "PAYMENT_REVIEW_REQUIRED",
        } };
    }
}

export async function getPaymentProgress(orderId) {
    const res = await axios.get(`${prefix}/${encodeURIComponent(orderId)}/status`, {
        headers: {Authorization: `Bearer ${getAccessToken()}`}, withCredentials: true,
    });
    return res.data;
}

export async function reconcilePayment(orderId) {
    const res = await axios.post(`${prefix}/${encodeURIComponent(orderId)}/reconcile`, null, {
        headers: {Authorization: `Bearer ${getAccessToken()}`}, withCredentials: true,
    });
    return res.data;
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
