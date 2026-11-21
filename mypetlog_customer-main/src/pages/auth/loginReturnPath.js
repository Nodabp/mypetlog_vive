import {canonicalOrderId, orderLoginReturnPath} from '../member/orderPresentation.js';

export function loginReturnPath(value) {
    if (typeof value === 'string') {
        const product = /^\/shop\/product\/([1-9][0-9]*)$/.exec(value);
        if (product && canonicalOrderId(product[1])) return value;
    }
    return orderLoginReturnPath(value);
}
