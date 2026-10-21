import axios from 'axios';
import {getAccessToken, removeAccessToken, setAccessToken} from "../hooks/store/tokenStore.jsx";
import {refreshRes} from "../api/authApi/LoginApi.jsx";
import {useUserStore} from "../hooks/store/useUserStore.js";

const api = axios.create({
    baseURL: '/api',
    withCredentials: true,
});

api.interceptors.request.use((config) => {
    const token = getAccessToken();
    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
});

axios.interceptors.response.use(
    response => response,
    async error => {
        if (error.response?.status === 401) {
            try {
                const refreshResObj = await refreshRes();
                const newAccess = refreshResObj.data.data?.accessToken || refreshResObj.data.accessToken;
                if (newAccess) {
                    const remember = localStorage.getItem("rememberMe") === "true";
                    setAccessToken(newAccess, remember);
                    error.config.headers.Authorization = `Bearer ${newAccess}`;
                    return axios(error.config); // 원래 요청 재시도
                }
            } catch (err) {
                console.warn("자동 재발급 실패, 로그아웃 처리");
                removeAccessToken();
                useUserStore.getState().clearUser();
                window.location.href = "/login";
            }
        }
        return Promise.reject(error);
    }
);
