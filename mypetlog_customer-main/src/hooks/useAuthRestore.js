import { useEffect } from "react";
import { refreshRes } from "../api/authApi/LoginApi.jsx";
import { useNavigate } from "react-router-dom";
import {getAccessToken, getTokenExpiration, setAccessToken} from "./store/tokenStore.jsx";

export default function useAuthRestore() {
    const navigate = useNavigate();

    useEffect(() => {
        async function restoreToken() {
            const token = getAccessToken();
            const expiration = getTokenExpiration(token);
            const now = new Date();

            if (!token || !expiration || now >= expiration) {
                try {
                    const data = await refreshRes();
                    setAccessToken(data.data.accessToken);
                } catch (err) {
                    console.log("토큰 복구 실패");
                    navigate("/login");
                }
            }
        }

        restoreToken();
    }, []);
}
