export function getMaxUsablePoints(balance, amount) {
    if (!Number.isSafeInteger(balance) || !Number.isSafeInteger(amount)) return 0;
    return Math.floor(Math.max(0, Math.min(balance, amount)) / 1000) * 1000;
}

export function normalizeUsedPoints(rawInput, maximum) {
    if (!/^\d+$/.test(String(rawInput))) return 0;
    const value = Number(rawInput);
    if (!Number.isSafeInteger(value)) return 0;
    return Math.floor(Math.max(0, Math.min(value, maximum)) / 1000) * 1000;
}

export function isCouponEligible(coupon, subtotal) {
    if (!coupon || !Number.isSafeInteger(subtotal) || subtotal < 0) return false;
    const minimum = Number(coupon.minOrderAmount);
    const value = Number(coupon.discountValue?.amount);
    return Number.isSafeInteger(minimum) && minimum >= 0 && subtotal >= minimum &&
        coupon.discountValue?.currency === 'KRW' && Number.isFinite(value) && value > 0 &&
        (coupon.discountType === 'FIXED' ? Number.isSafeInteger(value) :
            coupon.discountType === 'PERCENT' && value <= 100);
}

// KRW amounts are integers. Convert the decimal rate to a fraction before
// multiplying: floating point makes e.g. 3000 * 2.3 / 100 become 68.999... .
export function getWholeWonPercentageDiscount(subtotal, percent) {
    const rate = Number(percent);
    if (!Number.isSafeInteger(subtotal) || subtotal < 0 || !Number.isFinite(rate) || rate <= 0) return 0;
    if (rate >= 100) return subtotal;
    const [, integer, fraction = '', exponent = '0'] = /^(\d+)(?:\.(\d+))?(?:e([+-]?\d+))?$/.exec(String(rate));
    let numerator = BigInt(integer + fraction);
    let denominator = 100n;
    const scale = fraction.length - Number(exponent);
    if (scale >= 0) denominator *= 10n ** BigInt(scale);
    else numerator *= 10n ** BigInt(-scale);
    return Number(BigInt(subtotal) * numerator / denominator);
}

export function getCouponDiscount(coupon, subtotal) {
    if (!isCouponEligible(coupon, subtotal)) return 0;
    const value = Number(coupon.discountValue.amount);
    return Math.min(subtotal, coupon.discountType === 'FIXED' ? value : getWholeWonPercentageDiscount(subtotal, value));
}

export function buildPaymentOptions(coupon, subtotal, balance, rawPoints) {
    if (coupon && !isCouponEligible(coupon, subtotal)) return null;
    const remaining = subtotal - getCouponDiscount(coupon, subtotal);
    return {
        usedPoints: normalizeUsedPoints(rawPoints, getMaxUsablePoints(balance, remaining)),
        // Selecting the "no coupon" option must not send the sentinel ID 0.
        couponId: coupon?.id,
    };
}
