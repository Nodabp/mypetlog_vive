import {useRef, useState} from 'react';
import {useQuery} from '@tanstack/react-query';
import {getCartItems, modifyToCart, removeAllFromCart, removeOneFromCart} from '../../api/shopApi/shopCartItemApi.js';
import {readCart, cartTotal} from '../../pages/shop/cartModel.js';

export function useCartItems(userId) {
    const query = useQuery({queryKey:['cart',userId], queryFn:async () => {
        const items = readCart(await getCartItems(userId));
        return {items, total:cartTotal(items)};
    }, enabled:!!userId, retry:false, gcTime:0});
    const [pending, setPending] = useState(false);
    const [notice, setNotice] = useState(null);
    const lock = useRef(false);
    const refresh = async () => (await query.refetch({throwOnError:true})).data;
    const run = async action => {
        if (lock.current || !userId || !query.isSuccess) return false;
        lock.current = true; setPending(true); setNotice(null);
        try {
            const response = await action();
            if (response?.success !== true) throw new Error('Request rejected');
            await refresh();
            return true;
        } catch {
            // A write may have reached the server even when its response was lost.
            await query.refetch();
            setNotice({owner:userId, text:'변경 결과를 확인하지 못했어요. 다시 조회해 현재 수량과 금액을 확인해 주세요.'});
            return false;
        } finally {lock.current = false; setPending(false);}
    };
    const items = userId ? query.data?.items ?? [] : [];
    const updateQuantity = (id, delta) => {
        const item = items.find(value => value.id === id);
        const quantity = item?.quantity + delta;
        if (!item || !Number.isSafeInteger(quantity) || quantity < 1) return Promise.resolve(false);
        return run(() => modifyToCart({userId, productId:item.productId, optionId:item.optionId, quantity}));
    };
    const verify = async () => {
        if (lock.current || !userId) return null;
        lock.current = true; setPending(true); setNotice(null);
        try {return await refresh();}
        catch {setNotice({owner:userId,text:'장바구니를 다시 확인하지 못했어요. 잠시 후 다시 시도해 주세요.'});return null;}
        finally {lock.current = false;setPending(false);}
    };
    return {items, total:query.data?.total ?? 0, loading:!!userId && query.isPending, error:query.isError, busy:pending || query.isFetching,
        notice:notice && notice.owner === userId ? notice.text : '', retry:query.refetch, verify, updateQuantity,
        deleteCartItem:id => run(() => removeOneFromCart(id)), deleteAllCart:() => run(() => removeAllFromCart(userId))};
}
