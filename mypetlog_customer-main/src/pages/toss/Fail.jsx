import {useNavigate, useSearchParams} from "react-router-dom";

export function FailPage() {
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();
    const message = searchParams.get("message") || "결제 결과를 확인하지 못했습니다. 결제 내역 확인 후 문의해 주세요.";

    return (
        <div className="min-h-screen flex items-center justify-center">
            <div className="bg-white rounded-lg shadow-lg p-8 w-full max-w-md text-center">
                <h1 className="text-2xl font-bold mb-4">결제 상태를 확인해 주세요</h1>
                <p className="text-lg mb-6" role="alert">{message}</p>
                <button type="button" className="rounded bg-black text-white px-4 py-2"
                        onClick={() => navigate("/mypage")}>
                    마이페이지로 이동
                </button>
            </div>
        </div>
    );
}
