import {FaPaw, FaCircleUser} from "react-icons/fa6";
import {FaUnlockAlt} from "react-icons/fa";
import {useEffect, useState} from "react";
import {getGoogle, getKakao} from "../../api/authApi/OAuthApi.jsx";
import {loginMe, postLogin} from "../../api/authApi/LoginApi.jsx";
import {clearAuthentication} from '../../config/apiConfig.jsx';
import {Link, useLocation, useNavigate} from "react-router-dom";
import {orderLoginReturnPath} from "../member/orderPresentation.js";
import {setAccessToken} from "../../hooks/store/tokenStore.jsx";
import {toast} from "react-toastify";
import {useUserStore} from "../../hooks/store/useUserStore.js";


export default function Login() {
    const location = useLocation();
    const returnTo = orderLoginReturnPath(location.state?.from);
    const [username, setUsername] = useState("");
    const [password, setPassword] = useState("");
    const [rememberMe, setRememberMe] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const navigate = useNavigate();
    const user = useUserStore((state) => state.user);

    useEffect(() => {
        if (user) {
            toast.info("이미 로그인된 상태입니다.");
            navigate(returnTo, {replace:true});
        }
    }, [user,navigate,returnTo]);

    const handleKakaoLogin = async () => {
        try {
            const res = await getKakao();
            localStorage.setItem("rememberMe", rememberMe ? "true" : "false");
            window.location.href = res; // getKakao returns redirect URL
        } catch (err) {
            console.error("카카오 로그인 실패: ", err);
            toast.error("카카오 로그인 실패. 계정 상태를 확인해 주세요");
        }
    };

    const handleGoogleLogin = async () => {
        try {
            const res = await getGoogle();
            localStorage.setItem("rememberMe", rememberMe ? "true" : "false");
            window.location.href = res;
        } catch (err) {
            console.error("구글 로그인 실패: ", err);
            toast.error("구글 로그인 실패. 계정 상태를 확인해 주세요");
        }
    };

    const handleLogin = async () => {
        if (submitting) return;
        setSubmitting(true);
        try {
            // 1) 로그인 요청
            const res = await postLogin({ username, password, rememberMe });
            // 서버는 accessToken을 body로 반환하고 refresh를 HttpOnly cookie로 설정
            const returnedAccess = res.data.data?.accessToken || res.data.accessToken;
            if (!returnedAccess) {
                toast.error("로그인 실패: 토큰이 없습니다.");
                return;
            }

            // 2) access 저장 (rememberMe에 따라 저장 위치 결정)
            setAccessToken(returnedAccess, rememberMe);

            // 3) 사용자 정보 복구(또는 서버가 이미 응답에 제공하면 바로 사용)
            const me = await loginMe();
            const user = me.data.data.user;
            if (user) {
                useUserStore.getState().setUser(user, rememberMe);
            }

            window.location.href = returnTo;
        } catch {
            clearAuthentication();
            toast.error("로그인에 실패 했습니다. 아이디와 비밀번호를 확인하세요");
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <div
            className="relative h-screen bg-center bg-cover"
            style={{backgroundImage: "url('/noel.png')"}}
        >
            <div className="absolute inset-0 bg-black/50 flex items-center justify-center px-4">
                <div className="bg-white/70 backdrop-blur-md rounded-2xl shadow-2xl p-8 w-full max-w-sm space-y-6">

                    <div className="flex flex-col items-center space-y-2">
                        <FaPaw className="text-5xl"/>
                        <h1 className="text-2xl font-bold text-gray-800 tracking-wide">로그인</h1>
                        <p className="text-gray-500 text-sm">계정에 접속하여 서비스를 이용하세요</p>
                    </div>

                    <div
                        className="flex items-center gap-3 bg-gray-50 border border-gray-200 rounded-full px-4 py-2 shadow-sm focus-within:border-indigo-400 focus-within:ring-2 focus-within:ring-indigo-200 transition">
                        <FaCircleUser className="text-gray-500"/>
                        <label htmlFor="login-username" className="sr-only">아이디</label>
                        <input
                            id="login-username"
                            type="text"
                            placeholder="아이디"
                            value={username}
                            onChange={(e) => setUsername(e.target.value)}
                            className="bg-transparent outline-none text-sm placeholder-gray-400 flex-1"
                        />
                    </div>

                    <div
                        className="flex items-center gap-3 bg-gray-50 border border-gray-200 rounded-full px-4 py-2 shadow-sm focus-within:border-indigo-400 focus-within:ring-2 focus-within:ring-indigo-200 transition">
                        <FaUnlockAlt className="text-gray-500"/>
                        <label htmlFor="login-password" className="sr-only">비밀번호</label>
                        <input
                            id="login-password"
                            type="password"
                            placeholder="비밀번호"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            className="bg-transparent outline-none text-sm placeholder-gray-400 flex-1"
                        />
                    </div>

                    <div className="flex items-center justify-between text-sm text-gray-600">
                        <label className="flex items-center gap-2 cursor-pointer">
                            <input type="checkbox"
                                   className="accent-indigo-500"
                                   checked={rememberMe}
                                   onChange={(e) => setRememberMe(e.target.checked)}
                            />
                            Remember me
                        </label>
                        <a href="#" className="hover:text-indigo-500 transition">비밀번호 찾기</a>
                    </div>

                    <button
                        onClick={handleLogin}
                        disabled={submitting}
                        className="w-full bg-indigo-500 text-white py-2 rounded-full font-semibold shadow-md hover:bg-indigo-600 hover:shadow-lg transition">
                        로그인
                    </button>

                    <div className="flex items-center gap-3">
                        <div className="flex-1 h-px bg-gray-300"></div>
                        <span className="text-xs text-gray-400">또는</span>
                        <div className="flex-1 h-px bg-gray-300"></div>
                    </div>

                    <div className="flex flex-col gap-3">
                        {/* 카카오 로그인 버튼 이미지 */}
                        <button type="button" onClick={handleKakaoLogin}
                                className="block w-full cursor-pointer rounded focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-indigo-600">
                            <img src="/kakao_login_medium_narrow.png" alt="카카오 로그인" className="mx-auto"
                                 style={{width: 'auto', height: 'auto'}}/>
                        </button>

                        <button type="button" onClick={handleGoogleLogin}
                                className="block w-full cursor-pointer rounded focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-indigo-600">
                            <img src="/web_neutral_sq_SI@1x.png" alt="구글 로그인" className="mx-auto"
                                 style={{width: 'auto', height: 'auto'}}/>
                        </button>
                    </div>

                    <div className="text-center text-sm text-gray-600">
                        <div>
                            아직 계정이 없으신가요?{" "}
                        </div>
                        <Link to="/agree">
                            <div
                                className="bg-gradient-to-r from-indigo-500 to-purple-500 bg-clip-text text-transparent font-semibold hover:opacity-80 transition cursor-pointer">
                                회원가입
                            </div>
                        </Link>
                    </div>
                </div>
            </div>
        </div>
    );
}
