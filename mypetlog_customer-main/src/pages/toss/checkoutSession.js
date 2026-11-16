// Serialize access to Toss's single payment-method/agreement UI across remounts.
let uiQueue = Promise.resolve();
function enqueue(task) {
    const pending = uiQueue.then(task, task);
    uiQueue = pending.catch(() => {});
    return pending;
}

export function validCheckoutOrderId(id) {
    return typeof id === 'string' && /^[1-9]\d{0,18}$/.test(id) && BigInt(id) <= 9223372036854775807n;
}

export function createCheckoutSession({orderId, clientKey, customerKey, getAmount, loadTossPayments, onChange}) {
    let disposed = false;
    let widgets;
    let handles = [];
    let state = {status: 'loading', amount: null, message: '', retryable: false};
    const publish = patch => {
        state = {...state, ...patch};
        if (!disposed) onChange(state);
    };
    const destroy = async () => {
        const owned = handles;
        handles = [];
        await Promise.allSettled(owned.map(handle => Promise.resolve().then(() => handle.destroy())));
    };

    return {
        canCancel() {
            return !disposed && !['paying', 'processing'].includes(state.status) && !(state.status === 'failed' && !state.retryable);
        },
        async start() {
            try {
                if (!validCheckoutOrderId(orderId)) throw new Error('Invalid order');
                if (!clientKey || !customerKey) throw new Error('Missing configuration');
                const response = await getAmount(orderId);
                if (disposed) return;
                const raw = response?.totalAmount;
                if (!((typeof raw === 'number') || (typeof raw === 'string' && /^\d+$/.test(raw)))) throw new Error('Invalid amount');
                const value = Number(raw);
                if (!Number.isSafeInteger(value) || value <= 0) throw new Error('Invalid amount');
                const amount = {currency: 'KRW', value};
                publish({amount});
                const sdk = await loadTossPayments(clientKey);
                if (disposed) return;
                await enqueue(async () => {
                    if (disposed) return;
                    try {
                        widgets = sdk.widgets({customerKey});
                        await widgets.setAmount(amount);
                        if (disposed) return;
                        handles.push(await widgets.renderPaymentMethods({selector: '#payment-method', variantKey: 'DEFAULT'}));
                        if (disposed) return;
                        handles.push(await widgets.renderAgreement({selector: '#agreement', variantKey: 'AGREEMENT'}));
                        if (!disposed) publish({status: 'ready'});
                    } finally {
                        if (disposed) await destroy();
                    }
                });
            } catch {
                await enqueue(destroy);
                publish({status: 'failed', retryable: true, message: '결제 정보를 준비하지 못했습니다. 주문 상태를 확인한 뒤 다시 시도해 주세요.'});
            }
        },
        async requestPayment(origin) {
            if (disposed || state.status !== 'ready') return false;
            publish({status: 'paying', message: '', retryable: false});
            try {
                await widgets.requestPayment({orderId: `mypetlog1234567890_${orderId}`, orderName: '마이펫로그 주문',
                    successUrl: `${origin}/toss/success`, failUrl: `${origin}/toss/fail`});
                // Redirect flow: resolving the SDK request is not proof of server approval.
                publish({status: 'processing', message: '결제 결과를 확인하고 있습니다. 결제를 다시 요청하지 마세요.'});
                return true;
            } catch (error) {
                if (error?.code === 'USER_CANCEL' || error?.code === 'PAY_PROCESS_CANCELED') {
                    publish({status: 'ready', message: '결제창을 닫았습니다. 다시 결제할 수 있습니다.'});
                } else {
                    publish({status: 'failed', retryable: false, message: '결제 결과를 확인하지 못했습니다. 결제 내역을 확인한 뒤 문의해 주세요.'});
                }
                return false;
            }
        },
        dispose() {
            disposed = true;
            return enqueue(destroy);
        },
    };
}
