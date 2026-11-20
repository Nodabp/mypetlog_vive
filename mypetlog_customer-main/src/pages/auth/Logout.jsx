import { useEffect } from "react";
import { postLogout } from "../../api/authApi/LoginApi.jsx";
import { removeAccessToken } from "../../hooks/store/tokenStore.jsx";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { toast } from "react-toastify";
import {useState} from 'react';
import {Link} from 'react-router-dom';

const Logout = () => {
    const { clearUser } = useUserStore();
    const [failed, setFailed] = useState(false);

    useEffect(() => {
        const handleLogout = async () => {
            try {
                await postLogout();
                removeAccessToken();
                clearUser();
                window.location.href = "/";
            } catch {
                setFailed(true);
                toast.error("서버 로그아웃에 실패했습니다. 다시 시도해 주세요.");
            }
        };
        handleLogout();
    }, [clearUser]);

    return failed ? <div className="pg-auth" role="alert">로그아웃하지 못했습니다.
        <button onClick={() => window.location.reload()}>다시 시도</button>
        <Link to="/">홈으로</Link>
    </div> : <div className="pg-auth" role="status">로그아웃하고 있어요.</div>;
};

export default Logout;
