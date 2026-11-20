import { useEffect } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import {confirmPayment} from "../../api/paymentApi/tossApi.jsx";
import {paymentFailurePath} from "./paymentResult.js";


export function SuccessPage() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();

    useEffect(() => {
        let active = true;
        const baseData = {
            orderId: searchParams.get("orderId"),
            amount: searchParams.get("amount"),
            paymentKey: searchParams.get("paymentKey"),
        };

        async function confirmAndNotify() {
            const { ok, data } = await confirmPayment(baseData, "payReceive");
            if (!active) return;

            if (!ok) {
                navigate(paymentFailurePath(data, baseData.orderId));
                return;
            }

            navigate(`/toss/complete?orderId=${encodeURIComponent(baseData.orderId)}`, {replace:true});
        }

        confirmAndNotify();
        return () => { active = false; };
    }, []);

    return (
        <div className="pg-page pg-form-page"><h1>결제 결과 확인</h1><p role="status">서버에서 결제 결과를 확인하고 있어요. 잠시만 기다려 주세요.</p></div>
    );
}
