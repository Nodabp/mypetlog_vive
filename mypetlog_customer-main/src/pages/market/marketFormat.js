export const PRODUCT_STATUS = {ACTIVE: '판매 중', RESERVED: '예약 중', SOLD: '판매 완료', HIDDEN: '숨김'};
export const TRADE_STATUS = {REQUESTED: '요청 대기', CONFIRMED: '예약 확정', COMPLETED: '거래 완료', CANCELED: '취소', PAID: '기존 결제 기록'};
export const won = amount => Number(amount || 0).toLocaleString('ko-KR') + '원';
