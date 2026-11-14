import {useEffect, useState} from 'react';
import {getProductsByParents} from '../api/shopApi/shopProductApi.js';

export function useBestItems() {
    const [items, setItems] = useState([]);
    const [status, setStatus] = useState('loading');

    useEffect(() => {
        let active = true;
        getProductsByParents(null, {page: 0, size: 100, sortBy: 'createdAt', asc: false})
            .then(res => {
                if (!res.success || !Array.isArray(res.data?.content)) throw new Error('Invalid product response');
                if (active) {
                    setItems(res.data.content.filter(product => product.active).sort(() => Math.random() - 0.5).slice(0, 3));
                    setStatus('ready');
                }
            })
            .catch(() => { if (active) setStatus('error'); });
        return () => { active = false; };
    }, []);

    return {items, status};
}
