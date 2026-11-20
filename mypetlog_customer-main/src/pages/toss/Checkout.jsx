import {loadTossPayments} from "@tosspayments/tosspayments-sdk";
import {useEffect, useRef, useState} from "react";
import {createCheckoutSession, validCheckoutOrderId} from "./checkoutSession.js";
import {getAmount} from "../../api/paymentApi/tossApi.jsx";
import {cancelOrder} from "../../api/shopApi/shopOrderItemApi.js";
import {useNavigate, useSearchParams} from "react-router-dom";
import {toast} from "react-toastify";

const clientKey = import.meta.env.VITE_TOSS_CLIENTKEY;
const customerKey = import.meta.env.VITE_TOSS_CUSTOMERKEY;


export function CheckoutPage() {
    const [searchParams] = useSearchParams();
    const orderId = searchParams.get("orderId");
    return <CheckoutOrder key={orderId ?? 'missing'} orderId={orderId}/>;
}

function CheckoutOrder({orderId}) {
    const navigate = useNavigate();
    const [view, setView] = useState({status: 'loading', amount: null, message: '', retryable: false});
    const [attempt, setAttempt] = useState(0);
    const [canceling, setCanceling] = useState(false);
    const sessionRef = useRef(null);
    const cancelPending = useRef(false);
    const ready = view.status === 'ready' && !canceling;
    const paymentPending = view.status === 'paying' || view.status === 'processing';

    useEffect(() => {
        const session = createCheckoutSession({orderId, clientKey, customerKey, getAmount, loadTossPayments, onChange: setView});
        sessionRef.current = session;
        session.start();
        return () => {
            if (sessionRef.current === session) sessionRef.current = null;
            void session.dispose();
        };
    }, [orderId, attempt]);

    const handleCancel = async () => {
        if (cancelPending.current || paymentPending || !validCheckoutOrderId(orderId) || !sessionRef.current?.canCancel()) return;
        cancelPending.current = true;
        setCanceling(true);
        await sessionRef.current?.dispose();
        try {
            await cancelOrder('mypetlog1234567890_' + orderId);
            toast.info('주문이 취소되었습니다.');
            navigate('/');
        } catch {
            setView(current => ({...current, status: 'failed', retryable: true, message: '주문 취소 결과를 확인하지 못했습니다. 주문 상태를 다시 확인해 주세요.'}));
        } finally {
            cancelPending.current = false;
            setCanceling(false);
        }
    };
    const handlePayment = () => {
        if (ready && !cancelPending.current) void sessionRef.current?.requestPayment(window.location.origin);
    };

    return (
        <div className="pg-page pg-form-page">
            <h1>주문 결제</h1>
            {view.status === 'loading' && <p role="status">서버 금액과 결제 수단을 준비하고 있어요.</p>}
            {view.message && <p role="alert" className="mb-4 rounded-lg bg-amber-50 p-4 text-sm text-amber-900">{view.message}</p>}
            {view.retryable && !canceling && <button type="button" onClick={() => { setView({status: 'loading', amount: null, message: '', retryable: false}); setAttempt(value => value + 1); }} className="mb-4 text-[var(--pg-primary)] underline">결제 정보 다시 불러오기</button>}
            {/* 결제 수단 */}
            <div className="flex flex-col sm:flex-row gap-4 border-b-2 border-gray-300 pb-6 mb-6 relative">
                <div className="flex-1 flex flex-col justify-between">
                    <h2 className="font-bold text-lg sm:text-xl md:text-2xl mb-2">
                        결제 수단 선택
                    </h2>
                    <div id="payment-method" className="mt-2"></div>
                </div>
            </div>

            {/* 이용약관 */}
            <div className="flex flex-col sm:flex-row gap-4 border-b-2 border-gray-300 pb-6 mb-6 relative">
                <div className="flex-1 flex flex-col justify-between">
                    <h2 className="font-bold text-lg sm:text-xl md:text-2xl mb-2">
                        이용 약관
                    </h2>
                    <div id="agreement" className="mt-2"></div>
                </div>
            </div>

            {/* 금액 요약 */}
            <div className="flex flex-col sm:flex-row gap-4 border-b-2 border-gray-300 pb-6 mb-6 relative">
                <div className="flex-1 flex flex-col justify-between">
                    <h2 className="font-bold text-lg sm:text-xl md:text-2xl mb-2">
                        결제 금액
                    </h2>
                    <div className="text-right text-base sm:text-lg md:text-xl font-bold text-[var(--pg-primary)] space-y-1">
                        <p>최종 결제 금액: {view.amount ? view.amount.value.toLocaleString() : '확인 중'} 원</p>
                    </div>
                </div>
            </div>

            {/* 버튼 */}
            <div className="flex justify-end gap-3">
                <button
                    onClick={handleCancel}
                    disabled={canceling || paymentPending || !validCheckoutOrderId(orderId) || (view.status === 'failed' && !view.retryable)}
                    className="px-4 py-2 text-sm md:text-base font-medium bg-gray-100 border border-gray-300 rounded-lg hover:bg-gray-200 transition"
                >
                    취소
                </button>
                <button
                    onClick={handlePayment}
                    disabled={!ready}
                    className={`px-5 py-2 text-sm md:text-base font-semibold rounded-lg transition ${
                        ready
                            ? "bg-[var(--pg-primary)] text-white hover:bg-[var(--pg-primary)]"
                            : "bg-gray-300 text-gray-500 cursor-not-allowed"
                    }`}
                >
                    결제하기
                </button>
            </div>
        </div>
    );
}
