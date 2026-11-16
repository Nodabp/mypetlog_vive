import {useEffect, useRef, useState} from "react";
import {useNavigate, useSearchParams} from "react-router-dom";
import {getPaymentProgress, reconcilePayment} from "../../api/paymentApi/tossApi.jsx";
import {canonicalOrderId, orderDetailPath} from "../member/orderPresentation.js";
import {useUserStore} from "../../hooks/store/useUserStore.js";

export function FailPage() {
    const [searchParams] = useSearchParams();
    const userId = useUserStore(state => state.user?.id);
    return <PaymentResult key={`${userId}:${searchParams.toString()}`} orderId={canonicalOrderId(searchParams.get("orderId"))} userId={userId}/>;
}

function PaymentResult({orderId, userId}) {
    const navigate = useNavigate();
    const validOrder = !!orderId && !!userId;
    const initialMessage = "결제 상태를 서버에서 확인해 주세요.";
    const [message, setMessage] = useState(initialMessage);
    const [progress, setProgress] = useState(null);
    const [busy, setBusy] = useState(false);
    const pending = useRef(false);

    useEffect(() => {
        let active = true;
        setMessage(initialMessage);setProgress(null);
        if (validOrder) {
            pending.current = true;setBusy(true);
            getPaymentProgress(orderId).then(data => {
            if (active) { setProgress(data);setMessage(data.message); }
            }).catch(() => {if (active) setMessage("결제 상태를 불러오지 못했습니다. 잠시 후 다시 확인해 주세요.");})
                .finally(() => {if (active) {pending.current = false;setBusy(false);}});
        }
        return () => { active = false; };
    }, [orderId, validOrder, initialMessage]);

    async function refresh(reconcile = false) {
        if (!validOrder || pending.current) return;
        pending.current = true;
        setBusy(true);
        try {
            if (reconcile) await reconcilePayment(orderId);
            const data = await getPaymentProgress(orderId);
            setProgress(data);setMessage(data.message);
        } catch (error) {
            setMessage(error.response?.data?.message || "결제 상태를 확인하지 못했습니다. 잠시 후 다시 확인해 주세요.");
            try { setProgress(await getPaymentProgress(orderId)); } catch { /* Keep the last confirmed state. */ }
        } finally { pending.current = false;setBusy(false); }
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
                <button type="button" className="rounded bg-black text-white px-4 py-2" onClick={() => navigate(orderDetailPath(orderId))}>{validOrder ? "주문 상세 보기" : "주문 내역 보기"}</button>
            </div>
        </div>
    );
}
