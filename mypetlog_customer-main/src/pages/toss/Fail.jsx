import {useEffect, useState} from "react";
import {useNavigate, useSearchParams} from "react-router-dom";
import {getPaymentProgress, reconcilePayment} from "../../api/paymentApi/tossApi.jsx";

export function FailPage() {
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();
    const orderId = searchParams.get("orderId");
    const validOrder = /^(?:mypetlog1234567890_)?[1-9][0-9]*$/.test(orderId ?? "");
    const initialMessage = searchParams.get("message") || "결제 결과를 확인하지 못했습니다. 결제 내역 확인 후 문의해 주세요.";
    const [message, setMessage] = useState(initialMessage);
    const [progress, setProgress] = useState(null);
    const [busy, setBusy] = useState(false);

    useEffect(() => {
        let active = true;
        setMessage(initialMessage);setProgress(null);
        if (validOrder) getPaymentProgress(orderId).then(data => {
            if (active) { setProgress(data);setMessage(data.message); }
        }).catch(() => {});
        return () => { active = false; };
    }, [orderId, validOrder, initialMessage]);

    async function refresh(reconcile = false) {
        if (!validOrder || busy) return;
        setBusy(true);
        try {
            if (reconcile) await reconcilePayment(orderId);
            const data = await getPaymentProgress(orderId);
            setProgress(data);setMessage(data.message);
        } catch (error) {
            setMessage(error.response?.data?.message || "결제 상태를 확인하지 못했습니다. 잠시 후 다시 확인해 주세요.");
            try { setProgress(await getPaymentProgress(orderId)); } catch { /* Keep the last confirmed state. */ }
        } finally { setBusy(false); }
    }

    return (
        <div className="min-h-screen flex items-center justify-center">
            <div className="bg-white rounded-lg shadow-lg p-8 w-full max-w-md text-center">
                <h1 className="text-2xl font-bold mb-4">{progress?.processed ? "결제 완료가 확인되었습니다" : "결제 상태를 확인해 주세요"}</h1>
                <p className="text-lg mb-6" role="alert">{message}</p>
                {validOrder && <div className="flex justify-center gap-2 mb-4">
                    <button type="button" disabled={busy} className="border rounded px-3 py-2 disabled:opacity-50" onClick={() => refresh()}>상태 새로고침</button>
                    {progress?.canReconcile && <button type="button" disabled={busy} className="border rounded px-3 py-2 disabled:opacity-50" onClick={() => refresh(true)}>결제 결과 조회</button>}
                </div>}
                <button type="button" className="rounded bg-black text-white px-4 py-2" onClick={() => navigate("/mypage")}>마이페이지로 이동</button>
            </div>
        </div>
    );
}
