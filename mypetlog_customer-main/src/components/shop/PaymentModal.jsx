import React, { useMemo, useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";

export default function PaymentModal({
                                         onClose,
                                         onSubmit,
                                         point = { balance: 0 },
                                         couponList = [],
                                         originalAmount = 0,
                                         orderResult,
                                     }) {

    const [rawInput, setRawInput] = useState(""); // 입력된 값 그대로
    const [usedPoints, setUsedPoints] = useState(0);
    const [selectedCouponId, setSelectedCouponId] = useState();

    // 포인트 최대 사용 가능치
    const maxUsablePoints = useMemo(() => {
        return Math.min(point?.balance ?? 0, originalAmount);
    }, [point?.balance, originalAmount]);

    // 입력값 → 실제 사용 가능 포인트 계산
    useEffect(() => {
        let value = parseInt(rawInput, 10);
        if (isNaN(value)) value = 0;

        value = Math.floor(value / 1000) * 1000; // 1000 단위
        value = Math.min(value, maxUsablePoints);

        setUsedPoints(value);
    }, [rawInput, maxUsablePoints]);

    // 슬라이더 변경
    const handleSliderChange = (e) => {
        const value = Math.floor(Number(e.target.value) / 1000) * 1000;
        setRawInput(value.toString());
    };

    // 선택된 쿠폰 정보
    const selectedCoupon = useMemo(
        () => couponList.find((c) => c.id === selectedCouponId),
        [selectedCouponId, couponList]
    );

    // 쿠폰 할인액 계산
    const couponDiscount = useMemo(() => {
        if (!selectedCoupon) return 0;
        if (selectedCoupon.discountType === "FIXED") {
            return selectedCoupon.discountValue.amount;
        }
        if (selectedCoupon.discountType === "PERCENT") {
            return Math.floor(
                ((originalAmount - usedPoints) * selectedCoupon.discountValue.amount) / 100
            );
        }
        return 0;
    }, [selectedCoupon, originalAmount, usedPoints]);

    // 최종 결제 금액
    const finalAmount = Math.max(originalAmount - usedPoints - couponDiscount, 0);

    const handleFinalSubmit = () => {
        onSubmit({
            usedPoints,
            couponId: selectedCouponId,
        });
    };
    return (
        <div className="fixed inset-0 bg-black/80 flex items-center justify-center z-50">
            <div className="bg-white rounded-lg shadow-lg p-6 w-full max-w-md border border-gray-300">
                <h2 className="text-xl font-bold mb-4">결제 옵션 선택</h2>

                {/* 포인트 입력 */}
                <div className="mb-4">
                    <p className="text-sm text-gray-600 mb-1">
                        보유 포인트:{" "}
                        <span className="font-semibold">
                            {point?.balance?.toLocaleString() ?? 0}P
                        </span>
                    </p>

                    <label className="block mb-1 font-semibold">사용할 포인트</label>
                    <input
                        type="text"
                        inputMode="numeric"
                        value={rawInput}
                        onChange={(e) => setRawInput(e.target.value)}
                        className="w-full border border-gray-300 rounded px-3 py-2 mb-2"
                        placeholder={`최대 ${maxUsablePoints.toLocaleString()}P 사용 가능`}
                    />

                    {/* 슬라이더 */}
                    <input
                        type="range"
                        min={0}
                        max={maxUsablePoints}
                        step={1000}
                        value={usedPoints}
                        onChange={handleSliderChange}
                        className="w-full accent-indigo-500"
                    />

                    <p className="text-xs text-gray-500 mt-1">
                        {usedPoints.toLocaleString()}P 적용됩니다 (1000P 단위)
                    </p>
                </div>

                {/* 쿠폰 선택 */}
                <div className="mb-4">
                    <label className="block mb-1 font-semibold">쿠폰 선택</label>
                    <select
                        value={selectedCouponId ?? 0}
                        onChange={(e) =>
                            setSelectedCouponId(Number(e.target.value) || undefined)
                        }
                        className="w-full border border-gray-300 rounded px-3 py-2"
                    >
                        <option value={0}>쿠폰 선택 안함</option>
                        {couponList.map((c) => (
                            <option key={c.id} value={c.id}>
                                {c.name} ({c.code})
                            </option>
                        ))}
                    </select>
                </div>

                {/* 금액 요약 */}
                <div className="mb-4 border-t pt-4 space-y-1 text-sm">
                    <p>상품 금액: {originalAmount.toLocaleString()} 원</p>
                    <p>- 포인트 사용: {usedPoints.toLocaleString()} 원</p>
                    <p>- 쿠폰 할인: {couponDiscount.toLocaleString()} 원</p>
                    <p className="font-bold text-lg mt-2">
                        최종 결제 금액: {finalAmount.toLocaleString()} 원
                    </p>
                </div>

                {/* 버튼 영역 */}
                <div className="flex justify-end gap-2">
                    <button
                        onClick={onClose}
                        className="px-4 py-2 bg-gray-200 border border-gray-300 rounded hover:bg-gray-300 transition"
                    >
                        취소
                    </button>
                    <button
                        onClick={handleFinalSubmit}
                        className="px-4 py-2 bg-indigo-500 text-white rounded hover:bg-indigo-600 transition"
                    >
                        결제하기
                    </button>
                </div>
            </div>
        </div>
    );
}
