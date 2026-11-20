const won = value => {
    if (value?.currency !== 'KRW' || !Number.isSafeInteger(value?.amount) || value.amount < 0) throw new Error('금액을 확인할 수 없습니다.');
    return value.amount;
};

export function readCart(response) {
    if (response?.success !== true || !Array.isArray(response.data)) throw new Error('장바구니를 확인할 수 없습니다.');
    const ids = new Set();
    return response.data.map(item => {
        if (!Number.isSafeInteger(item.id) || item.id < 1 || ids.has(item.id) || !Number.isSafeInteger(item.quantity) || item.quantity < 1) throw new Error('장바구니 항목을 확인할 수 없습니다.');
        ids.add(item.id);
        return {id:item.id, productId:item.productId, optionId:item.optionId, name:item.productName, option:item.optionName || '기본 구성', quantity:item.quantity,
            linePrice:won(item.price), lineTotal:won(item.finalPrice), image:item.imageUrl};
    });
}

export function cartTotal(items) {
    const total = items.reduce((sum, item) => sum + item.lineTotal, 0);
    if (!Number.isSafeInteger(total)) throw new Error('합계를 확인할 수 없습니다.');
    return total;
}
