import {loadTossPayments} from "@tosspayments/tosspayments-sdk";
import {useEffect, useState} from "react";
import {getAmount} from "../../api/paymentApi/tossApi.jsx";
import {cancelOrder} from "../../api/shopApi/shopOrderItemApi.js";
import {useNavigate, useSearchParams} from "react-router-dom";
import {toast} from "react-toastify";

const clientKey = import.meta.env.VITE_TOSS_CLIENTKEY;
const customerKey = import.meta.env.VITE_TOSS_CUSTOMERKEY;


export function CheckoutPage() {
    const [amount, setAmount] = useState({currency: "KRW", value: 0});
    const [ready, setReady] = useState(false);
    const [widgets, setWidgets] = useState(null);

    /* 커스텀 */
    const [searchParams] = useSearchParams();
    const orderId = searchParams.get("orderId");
    const navigate = useNavigate();

    useEffect(() => {


        const fetchAmount = async () => {
            try {
                const response = await getAmount(orderId).then(res =>
                    setAmount({currency: "KRW", value: Number(res.totalAmount)}));
                console.log(response)
            } catch (err) {
                console.error(err)
            }
        }
        fetchAmount();
    }, [])

    // TossPayments 위젯 초기화
    useEffect(() => {
        async function initWidgets() {
            const tossPayments = await loadTossPayments(clientKey);
            const initializedWidgets = tossPayments.widgets({customerKey});
            setWidgets(initializedWidgets);
        }

        initWidgets();
    }, []);

    // 결제 UI 렌더링
    useEffect(() => {
        if (!widgets) return;

        async function renderWidgets() {
            await widgets.setAmount(amount);
            await Promise.all([
                widgets.renderPaymentMethods({
                    selector: "#payment-method",
                    variantKey: "DEFAULT",
                }),
                widgets.renderAgreement({
                    selector: "#agreement",
                    variantKey: "AGREEMENT",
                }),
            ]);
            setReady(true);
        }

        renderWidgets();
    }, [widgets]);

    // 주문 취소 처리
    const handleCancel = async () => {
        const hashingOrderID = "mypetlog1234567890_"+ orderId
        await cancelOrder(hashingOrderID)
            .then(data => {
                toast.error("주문이 취소 되었습니다.")
                navigate("/")
            })
            .catch(err => {
                toast.error(typeof err.response?.data?.message === "string"
                    ? err.response.data.message : "주문 취소실패")
                console.error(err)
            });
    };

    // 결제 요청 처리
    const handlePayment = async () => {
        try {
            await widgets.requestPayment({
                orderId: ("mypetlog1234567890_"+ orderId),
                orderName: "마이펫로그 주문",
                successUrl: `${window.location.origin}/toss/success`,
                failUrl: `${window.location.origin}/toss/fail`,
                customerEmail: "mypetlog@mymmy.com",
                customerName: "mypetlogBasic",
                customerMobilePhone: "01012345678",
            });
        } catch (error) {
            console.error(error);
        }
    };

    return (
        <div className="max-w-3xl mx-auto px-4 py-8">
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
                    <div className="text-right text-base sm:text-lg md:text-xl font-bold text-indigo-600 space-y-1">
                        <p>최종 결제 금액: {amount.value.toLocaleString()} 원</p>
                    </div>
                </div>
            </div>

            {/* 버튼 */}
            <div className="flex justify-end gap-3">
                <button
                    onClick={handleCancel}
                    className="px-4 py-2 text-sm md:text-base font-medium bg-gray-100 border border-gray-300 rounded-lg hover:bg-gray-200 transition"
                >
                    취소
                </button>
                <button
                    onClick={handlePayment}
                    disabled={!ready}
                    className={`px-5 py-2 text-sm md:text-base font-semibold rounded-lg transition ${
                        ready
                            ? "bg-indigo-500 text-white hover:bg-indigo-600"
                            : "bg-gray-300 text-gray-500 cursor-not-allowed"
                    }`}
                >
                    결제하기
                </button>
            </div>
        </div>
    );
}
