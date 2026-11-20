import { useMemo, useRef, useState } from "react";
import PlaygroundDialog from '../common/PlaygroundDialog.jsx';
import {getMaxUsablePoints, normalizeUsedPoints, getCouponDiscount, isCouponEligible, buildPaymentOptions} from '../../pages/shop/paymentOptions.js';

export default function PaymentModal({
                                         onClose,
                                         onSubmit,
                                         point = { balance: 0 },
                                         couponList = [],
                                         originalAmount = 0,
                                         busy = false,
                                     }) {

    const [rawInput, setRawInput] = useState(""); // 입력된 값 그대로
    const [selectedCouponId, setSelectedCouponId] = useState();
    const pending = useRef(false);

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

    const couponDiscount = getCouponDiscount(selectedCoupon, originalAmount);
    const couponValid = !selectedCoupon || isCouponEligible(selectedCoupon, originalAmount);
    const maxUsablePoints = getMaxUsablePoints(point?.balance ?? 0, originalAmount - couponDiscount);
    const usedPoints = normalizeUsedPoints(rawInput, maxUsablePoints);

    // 최종 결제 금액
    const finalAmount = Math.max(originalAmount - usedPoints - couponDiscount, 0);

    const handleFinalSubmit = async () => {
        if (!couponValid || busy || pending.current) return;
        pending.current = true;
        try {await onSubmit(buildPaymentOptions(selectedCoupon, originalAmount, point?.balance ?? 0, rawInput));}
        finally {pending.current = false;}
    };
    return (
        <PlaygroundDialog title="주문 할인 확인" onClose={onClose} busy={busy}>
            <fieldset disabled={busy} className="pg-dialog-form">

                {/* 포인트 입력 */}
                <div className="mb-4">
                    <p className="text-sm text-gray-600 mb-1">
                        보유 포인트:{" "}
                        <span className="font-semibold">
                            {point?.balance?.toLocaleString() ?? 0}P
                        </span>
                    </p>

                    <label htmlFor="order-points" className="block mb-1 font-semibold">사용할 포인트</label>
                    <input
                        type="text"
                        id="order-points"
                        inputMode="numeric"
                        value={rawInput}
                        onChange={(e) => setRawInput(e.target.value)}
                        className="w-full border border-gray-300 rounded px-3 py-2 mb-2"
                        placeholder={`최대 ${maxUsablePoints.toLocaleString()}P 사용 가능`}
                    />

                    {/* 슬라이더 */}
                    <input
                        type="range"
                        aria-label="사용할 포인트 조절"
                        min={0}
                        max={maxUsablePoints}
                        step={1000}
                        value={usedPoints}
                        onChange={handleSliderChange}
                        className="w-full accent-[var(--pg-primary)]"
                    />

                    <p className="text-xs text-gray-500 mt-1">
                        {usedPoints.toLocaleString()}P 적용됩니다 (1000P 단위)
                    </p>
                </div>

                {/* 쿠폰 선택 */}
                <div className="mb-4">
                    <label htmlFor="order-coupon" className="block mb-1 font-semibold">쿠폰 선택</label>
                    <select
                        id="order-coupon"
                        value={selectedCouponId ?? 0}
                        onChange={(e) =>
                            setSelectedCouponId(Number(e.target.value) || undefined)
                        }
                        className="w-full border border-gray-300 rounded px-3 py-2"
                    >
                        <option value={0}>쿠폰 선택 안함</option>
                        {couponList.map((c) => (
                            <option key={c.id} value={c.id} disabled={!isCouponEligible(c, originalAmount)}>
                                {c.name} ({c.code})
                                {originalAmount < Number(c.minOrderAmount) ? ` · 최소 ${Number(c.minOrderAmount).toLocaleString()}원` : ''}
                            </option>
                        ))}
                    </select>
                    {!couponValid && <p role="alert">현재 주문 금액에서는 이 쿠폰을 사용할 수 없습니다.</p>}
                </div>

                {/* 금액 요약 */}
                <div className="mb-4 border-t pt-4 space-y-1 text-sm">
                    <p>상품 금액: {originalAmount.toLocaleString()} 원</p>
                    <p>- 쿠폰 할인: {couponDiscount.toLocaleString()} 원</p>
                    <p>- 포인트 사용: {usedPoints.toLocaleString()} 원</p>
                    <p className="font-bold text-lg mt-2">
                        주문 예상 금액: {finalAmount.toLocaleString()} 원
                    </p>
                </div>
                <p className="ps-hint">주문을 생성한 뒤 서버가 확인한 최종 금액으로 결제를 준비합니다.</p>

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
                        disabled={!couponValid || busy}
                        className="px-4 py-2 bg-[var(--pg-primary)] text-white rounded hover:bg-[var(--pg-primary)] transition"
                    >
                        {busy ? '주문 생성 중…' : '주문 생성 후 결제로'}
                    </button>
                </div>
            </fieldset>
        </PlaygroundDialog>
    );
}
