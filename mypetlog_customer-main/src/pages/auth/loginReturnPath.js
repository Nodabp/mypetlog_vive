import {canonicalOrderId, orderLoginReturnPath} from '../member/orderPresentation.js';

export function loginReturnPath(value) {
    if (typeof value === 'string') {
        const product = /^\/shop\/product\/([1-9][0-9]*)$/.exec(value);
        if (product && canonicalOrderId(product[1])) return value;
        const market = /^\/market\/([1-9][0-9]{0,18})$/.exec(value);
        if (market && canonicalOrderId(market[1])) return value;
        if (/^\/market\/chats(?:\?page=[1-9][0-9]{0,5}|\/[A-Za-z0-9_-]{1,60})?$/.test(value)) return value;
    }
    return orderLoginReturnPath(value);
}
