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
    } catch (error) {
        console.log("결제 확인 요청 실패", error);
        return { ok: false, data: { message: "Network Error", code: 500 } };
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