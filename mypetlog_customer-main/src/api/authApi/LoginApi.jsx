import axios from "axios";
import { API_SERVER_HOST } from "../apiSource.js";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/auth`;

// 반환값: axios response 객체를 그대로 반환(상위에서 data 사용)
export const postLogin = async ({ username, password, rememberMe }) => {
    const res = await axios.post(
        `${prefix}/login`,
        { username, password, rememberMe },
        {
            headers: { "Content-Type": "application/json" },
            withCredentials: true, // 중요: 서버가 Set-Cookie (refresh token) 할 수 있게함
        }
    );
    return res;
};

export const loginMe = async () => {
    const res = await axios.get(`${prefix}/me`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res;
};

export const postLogout = async () => {
    const res = await axios.post(
        `${prefix}/logout`,
        null,
        {
            headers: {
                "Content-Type": "application/json",
                Authorization: `Bearer ${getAccessToken()}`,
            },
            withCredentials: true,
        }
    );
    return res;
};

export const refreshRes = async () => {
    const res = await axios.post(
        `${prefix}/refresh`,
        null,
        {
            headers: { "Content-Type": "application/json" },
            withCredentials: true, // 브라우저가 refreshToken 쿠키를 보내도록
        }
    );
    return res;
};
