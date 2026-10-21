import {useState, useEffect} from "react";
import {RouterProvider} from "react-router-dom";
import Intro from "./pages/Intro.jsx";
import {
    getAccessToken,
    getTokenExpiration,
    setAccessToken,
    removeAccessToken,
} from "./hooks/store/tokenStore.jsx";
import {loginMe, refreshRes} from "./api/authApi/LoginApi.jsx";
import router from "./router/router.jsx";
import "./App.css";
import AOS from "aos";
import "aos/dist/aos.css";
import {useUserStore} from "./hooks/store/useUserStore.js";

export default function App() {
    const [showIntro, setShowIntro] = useState(false);
    const {restoreUser} = useUserStore();

    useEffect(() => {
        /* AOS 세팅 */
        AOS.init({duration: 600, once: true});
    }, []);


    useEffect(() => {
        const script = document.createElement("script");
        script.src = "https://embed.tawk.to/68b688f2721af15d8752d1ca/1j44gdt3n";
        script.async = true;
        document.body.appendChild(script);
    }, []);

    useEffect(() => {
        const hasVisited = localStorage.getItem("hasVisited");
        if (!hasVisited) setShowIntro(true);
        restoreUser();
    }, [restoreUser]);

    useEffect(() => {
        async function restoreTokenAndUser() {

            // 1) 먼저 판단: accessToken 있나? 만료되었나?
            const token = getAccessToken();
            const expiration = getTokenExpiration(token);
            const now = new Date();

            try {
                if (token && expiration && now < expiration) {
                    // access 유효: 바로 /me로 사용자 복구 시도
                    const res = await loginMe();
                    const user = res.data.data.user;
                    if (user) {
                        useUserStore.getState().setUser(user, localStorage.getItem("rememberMe") === "true");
                        return;
                    }
                }

                // 2) access가 없거나 만료됨 -> /refresh 시도
                const refreshResObj = await refreshRes(); // 서버는 쿠키로 refresh를 받음

                // 성공하면 서버가 accessToken을 응답 바디로 줌
                const newAccess = refreshResObj.data.data?.accessToken || refreshResObj.data.accessToken;
                if (newAccess) {
                    const remember = localStorage.getItem("rememberMe") === "true";
                    setAccessToken(newAccess, remember);
                    // 이제 /me로 사용자 복구
                    const me = await loginMe();
                    const user = me.data.data.user;
                    if (user) useUserStore.getState().setUser(user, remember);
                    return;
                }

                // 3) 둘 다 실패하면 클리어
                removeAccessToken();
                useUserStore.getState().clearUser();
            } catch (err) {
                // refresh 실패 or /me 실패 시 사용자 클리어
                console.warn("토큰/유저 복구 실패", err);
                removeAccessToken();
                useUserStore.getState().clearUser();
            }
        }

        if (!showIntro) restoreTokenAndUser();
    }, [showIntro]);

    useEffect(() => {
        // 브라우저 종료(언로드) 시 세션 전용 저장소 정리
        const handleUnload = () => {
            const rememberMe = localStorage.getItem("rememberMe") === "true";
            if (!rememberMe) {
                sessionStorage.removeItem("accessToken");
                sessionStorage.removeItem("user");
            }
        };

        window.addEventListener("beforeunload", handleUnload);
        return () => window.removeEventListener("beforeunload", handleUnload);
    }, []);

    const handleIntroFinish = () => {
        localStorage.setItem("hasVisited", "true");
        setShowIntro(false);
    };

    return showIntro ? <Intro onFinish={handleIntroFinish}/> : <RouterProvider router={router}/>;
}
