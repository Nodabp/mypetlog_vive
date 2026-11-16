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
        <></>
    );
}
