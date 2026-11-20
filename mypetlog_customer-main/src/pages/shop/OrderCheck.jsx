import { useEffect, useRef, useState } from "react";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { createOrder } from "../../api/shopApi/shopOrderItemApi.js";
import CartItem from "../../components/shop/CartItem.jsx";
import { useCartItems } from "../../hooks/shop/useCartItem.js";
import { getAvailableCoupons } from "../../api/shopApi/shopCouponApi.js";
import { getPointBalance } from "../../api/shopApi/shopPointApi.js";
import PaymentModal from "../../components/shop/PaymentModal.jsx";
import ShippingForm from "../../components/shop/ShippingForm.jsx";
import {getUserAddress} from "../../api/myPageApi/UserAddressApi.js";
import {toast} from "react-toastify";
import {Link, useNavigate} from "react-router-dom";

function OrderCheckContent() {
    const user = useUserStore((state) => state.user);
    const {
        items,
        total,
        updateQuantity,
        deleteCartItem,
        loading, error, busy, notice, retry,
    } = useCartItems(user?.id);

    const [form, setForm] = useState({
        receiverName: "",
        receiverPhone: "",
        shippingAddress: {
            country: "대한민국",
            state: "",
            city: "",
            street: "",
            zipCode: "",
        },
        deliveryMemo: "",
        currency: "KRW",
    });

    const [coupon, setCoupon] = useState([]);
    const [point, setPoint] = useState({ balance: 0 });
    const [isModalOpen, setIsModalOpen] = useState(false);
    const [orderResult, setOrderResult] = useState(null);
    const [submitting, setSubmitting] = useState(false);
    const submitLock = useRef(false);
    const [userAddress, setUserAddress] = useState([]);
    const [supportStatus,setSupportStatus] = useState('loading');
    const [supportAttempt,setSupportAttempt] = useState(0);
    const navigate = useNavigate();

    useEffect(() => {
        if (!user?.id) return;
        let active=true;
        setSupportStatus('loading');
        Promise.all([getAvailableCoupons(user.id),getPointBalance(user.id),getUserAddress(user.id)])
            .then(([coupons,points,addresses])=>{
                if(!active)return;
                if(!Array.isArray(coupons)||!Number.isFinite(points?.balance)||!Array.isArray(addresses))throw new Error('Invalid order support response');
                setCoupon(coupons);setPoint(points);setUserAddress(addresses);setSupportStatus('ready');
            }).catch(()=>{if(active)setSupportStatus('error');});
        return ()=>{active=false;};
    },[user?.id,supportAttempt]);

    const handleFinalSubmit = async ({ usedPoints, couponId }) => {
        if (submitLock.current || busy || loading || error || supportStatus !== 'ready' || !items.length) return;
        submitLock.current = true; setSubmitting(true);
        try {
            const res = await createOrder(user?.id, {
                ...form,
                usedPoints,
                couponId,
            });
            setOrderResult(res);
            setIsModalOpen(false);
        } catch (error) {
            console.error("주문 생성 실패:", error);
            toast.error("주문 생성 결과를 확인하지 못했어요. 주문 내역을 먼저 확인해 주세요.");
        } finally {
            submitLock.current = false; setSubmitting(false);
        }
    };

    useEffect(() => {
        if (orderResult?.orderId) {
            navigate("/toss/checkout?orderId=" + orderResult.orderId);
        }
    }, [orderResult,navigate]);



    const isFormValid =
        form.receiverName.trim() !== "" &&
        form.receiverPhone.trim() !== "" &&
        form.shippingAddress.state.trim() !== "" &&
        form.shippingAddress.city.trim() !== "" &&
        form.shippingAddress.street.trim() !== "" &&
        form.shippingAddress.zipCode.trim() !== "";

    return (
        <div className="pg-page pg-form-page">
            <h1 className="text-2xl font-bold mb-6">주문 결제</h1>
            {!user && <p role="alert"><Link to="/login">로그인 후 주문할 수 있어요.</Link></p>}
            {loading && <p role="status">주문 상품을 확인하고 있어요.</p>}
            {error && <p role="alert">상품을 불러오지 못했어요. <button onClick={() => retry()}>다시 조회</button></p>}
            {notice && <p role="alert">{notice}</p>}
            {user && supportStatus==='loading' && <p role="status">배송지와 할인 정보를 확인하고 있어요.</p>}
            {user && supportStatus==='error' && <p role="alert">배송지 또는 할인 정보를 불러오지 못했어요. <button onClick={()=>setSupportAttempt(value=>value+1)}>다시 조회</button></p>}
            {user && !loading && !error && !items.length && <p>주문할 상품이 없어요. <Link to="/shop">펫샵 둘러보기</Link></p>}

            {/* 장바구니 */}
            <section className="mb-10">
                <h2 className="text-xl font-bold text-gray-700 mb-4 pl-2">주문 상품</h2>
                <div className="flex flex-col gap-4">
                    {items.map((item) => (
                        <CartItem
                            key={item.id}
                            item={item}
                            onDelete={deleteCartItem}
                            onUpdate={updateQuantity}
                            disabled={busy || submitting || supportStatus !== 'ready'}
                        />
                    ))}
                </div>
                <div className="mt-4 text-right font-semibold text-[var(--pg-primary)] text-lg">
                    상품 합계: {total.toLocaleString()}원
                </div>
            </section>

            <ShippingForm form={form} setForm={setForm} addressList={userAddress} />

            {/* 결제 버튼 */}
            <div className="text-right">
                <button
                    onClick={() => setIsModalOpen(true)}
                    disabled={!user || !isFormValid || !items.length || loading || error || busy || submitting || supportStatus !== 'ready'}
                    className={`px-6 py-3 font-bold rounded transition ${
                        isFormValid ? "bg-[var(--pg-primary)] text-white hover:bg-[var(--pg-primary)]" : "bg-gray-300 text-gray-500 cursor-not-allowed"
                    }`}
                >
                    주문 할인 확인
                </button>

            </div>

            {/* 결제 모달 */}
            {isModalOpen && (
                <PaymentModal
                    onClose={() => setIsModalOpen(false)}
                    onSubmit={handleFinalSubmit}
                    point={point}
                    couponList={coupon}
                    originalAmount={total}
                    busy={submitting}
                />
            )}
        </div>
    );
}

export default function OrderCheck(){const id=useUserStore(state=>state.user?.id);return <OrderCheckContent key={id ?? "guest"}/>;}
