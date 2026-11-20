import {useEffect, useState} from 'react';
import {useSearchParams} from 'react-router-dom';
import {Search, PawPrint} from 'lucide-react';
import {getProductsByParents} from '../../api/shopApi/shopProductApi.js';
import categoryUI from '../../data/shopData.jsx';
import ProductCard from '../../components/shop/ProductCard.jsx';
import './shop-playground.css';

const sorts = {latest: ['createdAt', false], low: ['price.amount', true], high: ['price.amount', false]};
const readNumber = (params, key, fallback, minimum) => {
    const value = Number(params.get(key) ?? fallback);
    return Number.isSafeInteger(value) && value >= minimum ? value : fallback;
};

export default function Shop() {
    const [params, setParams] = useSearchParams();
    const query = params.toString();
    const category = categoryUI.find(item => item.label === params.get('category')) ?? categoryUI[0];
    const sort = Object.hasOwn(sorts, params.get('sort')) ? params.get('sort') : 'latest';
    const page = readNumber(params, 'page', 1, 1);
    const [keyword, setKeyword] = useState(params.get('keyword') ?? '');
    const [result, setResult] = useState({query: null, status: 'loading', items: [], totalPages: 0});
    const [attempt, setAttempt] = useState(0);
    useEffect(() => {
        let active = true;
        const search = new URLSearchParams(query);
        setKeyword(search.get('keyword') ?? '');
        setResult({query, status: 'loading', items: [], totalPages: 0});
        const minAmount = readNumber(search, 'minAmount', 0, 0);
        getProductsByParents(category.id, {
            page, size: 12, sortBy: sorts[sort][0], asc: sorts[sort][1], keyword: search.get('keyword') ?? '',
            minAmount, maxAmount: readNumber(search, 'maxAmount', 1000000, minAmount),
        }).then(response => {
            if (!response.success || !Array.isArray(response.data?.content)) throw new Error('Invalid product response');
            if (active) setResult({query, status: 'ready', items: response.data.content.filter(item => item.active), totalPages: response.data.totalPages});
        }).catch(() => { if (active) setResult({query, status: 'error', items: [], totalPages: 0}); });
        return () => { active = false; };
    }, [query, category.id, sort, page, attempt]);
    const update = changes => {
        const next = new URLSearchParams(params);
        Object.entries(changes).forEach(([key, value]) => next.set(key, String(value)));
        setParams(next);
    };
    const status = result.query === query ? result.status : 'loading';
    return <div className="pg-container ps-shop">
        <header className="ps-page-heading"><p className="ps-eyebrow">LITTLE THINGS, LOTS OF LOVE</p><h1>작은 취향을 모았어요</h1><p>잘 먹고, 잘 놀고, 오래 함께 걷기.</p></header>
        <form className="ps-search" onSubmit={event => {event.preventDefault(); update({keyword: keyword.trim(), page: 1});}}>
            <label htmlFor="ps-keyword" className="sr-only">상품 검색어</label>
            <Search size={20} aria-hidden="true"/><input id="ps-keyword" value={keyword} onChange={event => setKeyword(event.target.value)} placeholder="어떤 취향을 찾고 있나요?"/>
            <button type="submit">검색</button>
        </form>
        <div className="ps-filters"><div className="ps-chips" role="group" aria-label="상품 분류">
            {categoryUI.map(item => <button key={item.label} type="button" aria-pressed={category.label === item.label} onClick={() => update({category: item.label, page: 1})}>{item.label}</button>)}
        </div><label className="ps-sort">정렬<select value={sort} onChange={event => update({sort: event.target.value, page: 1})}><option value="latest">최신순</option><option value="low">기본 가격 낮은순</option><option value="high">기본 가격 높은순</option></select></label></div>
        <div className="ps-results-heading"><h2>{category.label === '전체' ? '모든 작은 취향' : category.label}</h2><p>가격 정렬은 할인 전 기본 가격 기준입니다.</p></div>
        {status === 'loading' ? <div className="ps-state" role="status">상품을 불러오고 있어요.</div>
            : status === 'error' ? <div className="ps-state" role="alert"><PawPrint aria-hidden="true"/><p>상품을 불러오지 못했어요.</p><button className="ps-button ps-secondary" onClick={() => setAttempt(value => value + 1)}>다시 시도</button></div>
            : !result.items.length ? <div className="ps-state"><PawPrint aria-hidden="true"/><h2>아직 만나는 취향이 없어요</h2><p>다른 검색어나 분류로 찾아보세요.</p><button className="ps-button ps-secondary" onClick={() => setParams({})}>전체 상품 보기</button></div>
            : <div className="ps-grid">{result.items.map(product => <ProductCard key={product.id} product={product} search={query}/>)}</div>}
        {status === 'ready' && result.totalPages > 1 && <nav className="ps-pagination" aria-label="상품 목록 페이지"><button disabled={page <= 1} onClick={() => update({page: page - 1})}>이전</button><span aria-live="polite">{page} / {result.totalPages}</span><button disabled={page >= result.totalPages} onClick={() => update({page: page + 1})}>다음</button></nav>}
    </div>;
}
