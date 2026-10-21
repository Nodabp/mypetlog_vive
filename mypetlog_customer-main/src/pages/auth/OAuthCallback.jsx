import { useEffect } from "react";
import { useNavigate } from "react-router-dom";
import { loginMe, refreshRes } from "../../api/authApi/LoginApi.jsx";
import { toast } from "react-toastify";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { setAccessToken } from "../../hooks/store/tokenStore.jsx";

const OAuthCallback = () => {
    const navigate = useNavigate();

    useEffect(() => {
        const fetchUser = async () => {
            try {

                try {
                    const me = await loginMe();
                    const user = me.data.data.user;
                    if (user) {
                        useUserStore.getState().setUser(user, localStorage.getItem("rememberMe") === "true");
                        await refreshRes(); // ensure access is freshest
                        navigate("/");
                        return;
                    }
                } catch (e) {
                    e.preventDefault()
                    console.error(e);
                }

                const ref = await refreshRes();
                const newAccess = ref.data.data?.accessToken || ref.data.accessToken;
                if (newAccess) {
                    const remember = localStorage.getItem("rememberMe") === "true";
                    setAccessToken(newAccess, remember);
                    const me2 = await loginMe();
                    const user2 = me2.data.data.user;
                    if (user2) useUserStore.getState().setUser(user2, remember);
                    navigate("/");
                    return;
                }

                throw new Error("OAuth flow didn't produce access token");
            } catch (err) {
                console.error("OAuth callback 처리 오류", err);
                toast.error("소셜 로그인 중 오류가 발생했습니다.");
                navigate("/login");
            }
        };

        fetchUser();
    }, [navigate]);

    return <div>로그인 처리중...</div>;
};

export default OAuthCallback;
