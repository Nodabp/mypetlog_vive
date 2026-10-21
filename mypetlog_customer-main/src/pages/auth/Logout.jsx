import { useEffect } from "react";
import { postLogout } from "../../api/authApi/LoginApi.jsx";
import { removeAccessToken } from "../../hooks/store/tokenStore.jsx";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { toast } from "react-toastify";

const Logout = () => {
    const { clearUser } = useUserStore();

    useEffect(() => {
        const handleLogout = async () => {
            try {
                await postLogout();
            } catch (err) {
                console.error("서버 로그아웃 실패:", err);
                toast.error("로그아웃 실패 : 클라이언트 상태를 확인 해주세요");
            } finally {
                removeAccessToken();
                clearUser();
                window.location.href = "/";
            }
        };
        handleLogout();
    }, [clearUser]);

    return <div>로그아웃 중입니다..</div>;
};

export default Logout;
