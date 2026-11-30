import {test} from 'node:test';
import assert from 'node:assert/strict';
import {CANCEL_LOCKED_NOTICE, cancelErrorMessage, orderCancelAvailability, orderShipment, orderStatus} from '../src/pages/member/orderPresentation.js';

test('every order status has its customer label and unknown values stay explicit', () => {
    assert.deepEqual(
        ['CREATED', 'PAID', 'PACKING', 'SHIPPED', 'DELIVERED', 'CANCELED', 'REFUNDED'].map(orderStatus),
        ['결제 대기', '결제 완료', '배송 준비 중', '배송 중', '배송 완료', '취소', '환불 완료'],
    );
    for (const value of [undefined, null, '', 'paid', 'toString', '__proto__', 1]) assert.equal(orderStatus(value), '상태 확인 필요');
});

test('cancel button only for CREATED and PAID; support notice from PACKING onward', () => {
    assert.equal(orderCancelAvailability('CREATED'), 'cancelable');
    assert.equal(orderCancelAvailability('PAID'), 'cancelable');
    for (const status of ['PACKING', 'SHIPPED', 'DELIVERED']) assert.equal(orderCancelAvailability(status), 'contact-support');
    for (const status of ['CANCELED', 'REFUNDED', undefined, 'UNKNOWN']) assert.equal(orderCancelAvailability(status), 'none');
    assert.equal(CANCEL_LOCKED_NOTICE, '배송 준비가 시작되어 직접 취소할 수 없습니다. 고객센터로 문의해 주세요.');
});

test('shipment rows appear only for values the server recorded', () => {
    assert.deepEqual(orderShipment({courier: null, trackingNumber: null, shippedAt: null, deliveredAt: null}), []);
    assert.deepEqual(orderShipment({}), []);
    assert.deepEqual(orderShipment(undefined), []);
    assert.deepEqual(orderShipment({courier: 'CJ대한통운', trackingNumber: '123456789012', shippedAt: '2026-11-30T14:05:31', deliveredAt: null}), [
        {label: '택배사 · 송장번호', value: 'CJ대한통운 · 123456789012'},
        {label: '발송일', value: '2026-11-30 14:05'},
    ]);
    assert.deepEqual(orderShipment({courier: '한진택배', trackingNumber: '9', shippedAt: '2026-11-29T09:00:00', deliveredAt: '2026-12-01T18:30:00.123'}).map(row => row.value),
        ['한진택배 · 9', '2026-11-29 09:00', '2026-12-01 18:30']);
    assert.deepEqual(orderShipment({courier: '  ', trackingNumber: 'X1'}), [{label: '택배사 · 송장번호', value: 'X1'}]);
});

const failure = (status, data) => ({response: {status, data}});

test('cancel errors prefer the server ApiResponse message', () => {
    const message = '결제사 취소 결과를 확인하고 있습니다. 확인이 끝나면 주문 상태에 반영됩니다.';
    assert.equal(cancelErrorMessage(failure(409, {success: false, data: null, message})), message);
    assert.equal(cancelErrorMessage(failure(503, {success: false, data: null, message: '서버 문구'})), '서버 문구');
});

test('cancel errors without a message fall back to code, then HTTP status', () => {
    assert.match(cancelErrorMessage(failure(409, {code: 'REFUND_PROCESSING'})), /취소를 처리하고 있습니다/);
    assert.match(cancelErrorMessage(failure(409, {code: 'CANCELLATION_REVIEW_REQUIRED'})), /결제사 취소 결과를 확인/);
    assert.match(cancelErrorMessage(failure(409, {code: 'REFUND_FAILED'})), /고객센터/);
    assert.match(cancelErrorMessage(failure(503, {code: 'PAYMENT_PROVIDER_UNAVAILABLE'})), /잠시 후 다시 시도/);
    assert.match(cancelErrorMessage(failure(503, null)), /잠시 후 다시 시도/);
    assert.match(cancelErrorMessage(failure(409, {message: '  '})), /주문 상태를 다시 확인/);
    assert.match(cancelErrorMessage(failure(409, {code: 'toString'})), /주문 상태를 다시 확인/);
    assert.match(cancelErrorMessage(new Error('Network Error')), /취소 결과를 확인하지 못했습니다/);
    assert.match(cancelErrorMessage(failure(500, {})), /취소하지 못했습니다/);
});
