import React, { useEffect, useState } from "react";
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
import {useNavigate} from "react-router-dom";

export default function OrderCheck() {
    const user = useUserStore((state) => state.user);
    const {
        items,
        total,
        updateQuantity,
        deleteCartItem,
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
    const [userAddress, setUserAddress] = useState([]);
    const [fistAddress, setFistAddress] = useState(null);
    const navigate = useNavigate();

    useEffect(() => {
        if (!user?.id) return;

        getAvailableCoupons(user.id).then(setCoupon).catch((err) => {
            console.error("쿠폰 불러오기 실패:", err);
            setCoupon([]);
        });

        getPointBalance(user.id).then(setPoint).catch((err) => {
            console.error("포인트 불러오기 실패:", err);
            setPoint({ balance: 0 });
        });
        getUserAddress(user.id).then(data => {
            setUserAddress(data)
            setFistAddress(data.filter(item => item.isDefault === true)[0])
        }).catch((err) => {
            console.error("주소 불러오기 실패",err)
        })
    }, [user?.id]);

    console.log("디폴트 파싱",fistAddress)
    console.log("주소 목록",userAddress)
    const handleFinalSubmit = async ({ usedPoints, couponId }) => {
        try {
            const res = await createOrder(user?.id, {
                ...form,
                usedPoints,
                couponId,
            });
            console.log("Order Response:", res);
            setOrderResult(res);
            setIsModalOpen(false);
        } catch (error) {
            console.error("주문 생성 실패:", error);
            toast.error("주문에 실패 하였습니다.");
        }
    };

    useEffect(() => {
        if (orderResult?.orderId) {
            navigate("/toss/checkout?orderId=" + orderResult.orderId);
        }
    }, [orderResult]);



    const isFormValid =
        form.receiverName.trim() !== "" &&
        form.receiverPhone.trim() !== "" &&
        form.shippingAddress.state.trim() !== "" &&
        form.shippingAddress.city.trim() !== "" &&
        form.shippingAddress.street.trim() !== "" &&
        form.shippingAddress.zipCode.trim() !== "";

    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-20 pt-4 mb-10">
            <h1 className="text-2xl font-bold mb-6">주문 결제</h1>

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
                        />
                    ))}
                </div>
                <div className="mt-4 text-right font-semibold text-indigo-600 text-lg">
                    총 금액: {total.toLocaleString()}원
                </div>
            </section>

            <ShippingForm form={form} setForm={setForm} addressList={userAddress} />

            {/* 결제 버튼 */}
            <div className="text-right">
                <button
                    onClick={() => setIsModalOpen(true)}
                    disabled={!isFormValid}
                    className={`px-6 py-3 font-bold rounded transition ${
                        isFormValid ? "bg-indigo-500 text-white hover:bg-indigo-600" : "bg-gray-300 text-gray-500 cursor-not-allowed"
                    }`}
                >
                    결제하기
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
                    orderResult={orderResult}
                />
            )}
        </div>
    );
}
