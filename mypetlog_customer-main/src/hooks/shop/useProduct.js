import {useEffect, useState} from 'react';
import {getProductById} from '../../api/shopApi/shopProductApi.js';

export function useProduct(productId) {
    const [result, setResult] = useState({id: null, product: null, status: 'loading'});
    const [attempt, setAttempt] = useState(0);
    useEffect(() => {
        let active = true;
        setResult({id: productId, product: null, status: 'loading'});
        if (!Number.isSafeInteger(productId) || productId < 1) {
            setResult({id: productId, product: null, status: 'missing'});
            return;
        }
        getProductById(productId).then(response => {
            if (!response.success || !response.data?.id) throw new Error('Invalid product response');
            if (active) setResult({id: productId, product: response.data, status: 'ready'});
        }).catch(error => {
            if (active) setResult({id: productId, product: null, status: error.response?.status === 404 ? 'missing' : 'error'});
        });
        return () => { active = false; };
    }, [productId, attempt]);
    return {...(Object.is(result.id, productId) ? result : {product: null, status: 'loading'}), retry: () => setAttempt(value => value + 1)};
}
