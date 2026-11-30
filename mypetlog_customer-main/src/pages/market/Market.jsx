import MarketDialog from './MarketDialog.jsx';
import {useEffect, useState} from 'react';
import {Link, useSearchParams} from 'react-router-dom';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import {listMarket, changeMarketTrade, marketError} from '../../api/marketApi/marketApi.js';

import {PRODUCT_STATUS, TRADE_STATUS, won} from './marketFormat.js';
import ShopMedia from '../../components/shop/ShopMedia.jsx';
const views = {all: '전체 상품', mine: '내 판매글', favorites: '찜한 상품', buying: '구매 요청', selling: '받은 요청'};
const button = 'rounded-lg border border-gray-300 px-4 py-2 disabled:opacity-50 hover:bg-[var(--pg-soft)]';

export default function Market() {
    const user = useUserStore(state => state.user);
    const [params, setParams] = useSearchParams();
    const view = Object.hasOwn(views, params.get('view')) ? params.get('view') : 'all';
    const rawPage = Number(params.get('page') || 1);
    const page = Number.isSafeInteger(rawPage) && rawPage > 0 ? rawPage : 1;
    const keyword = params.get('keyword') || '';
    const [draft, setDraft] = useState(keyword);
    const [data, setData] = useState(null);
    const [loadedKey, setLoadedKey] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [revision, setRevision] = useState(0);
    const [pending, setPending] = useState(null);
    const [busy, setBusy] = useState(false);
    const privateView = view !== 'all';
    const dataKey = JSON.stringify([view, page, keyword, user?.id || null]);
    useEffect(() => setDraft(keyword), [keyword]);
    useEffect(() => {
        let active = true;
        setData(null); setError(''); setLoading(true);
        if (privateView && !user?.id) { setLoading(false); return; }
        listMarket(view, {page, size: 12, sortBy: 'createdAt', asc: false, ...(view === 'all' ? {keyword} : {})})
            .then(result => { if (active) {
                if (result.totalPages > 0 && page > result.totalPages) { setParams({view, page: result.totalPages, keyword}, {replace: true}); return; }
                setData(result); setLoadedKey(dataKey);
            } })
            .catch(reason => { if (active) setError(marketError(reason)); })
            .finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [view, page, keyword, privateView, user?.id, revision, setParams, dataKey]);
    const move = (nextView, nextPage = 1, search = keyword) => setParams({view: nextView, page: nextPage, keyword: nextView === 'all' ? search : ''});
    const confirm = async () => {
        if (busy) return;
        setBusy(true); setError('');
        try { await changeMarketTrade(pending.id, pending.status); setPending(null); setRevision(value => value + 1); }
        catch (reason) { setError(marketError(reason)); }
        finally { setBusy(false); }
    };
    const currentData = loadedKey === dataKey ? data : null;
    return <div className="pg-page">
        <div className="flex flex-wrap items-start justify-between gap-4 mb-6">
            <div><p className="pg-eyebrow">A LITTLE CLOSER, TOGETHER</p><h1>동네마켓</h1><p className="text-gray-600 mt-2">반려생활 용품을 이웃과 나누세요. 판매자와 직접 만나 거래합니다.</p></div>
            <div className="flex flex-wrap gap-2">
                {user?.id && <Link className="rounded-lg border border-[var(--pg-line)] px-5 py-3 hover:bg-[var(--pg-soft)]" to="/market/chats">내 채팅</Link>}
                <Link className="rounded-lg bg-[var(--pg-primary)] text-white px-5 py-3" to={user?.id ? '/market/new' : '/login'}>판매글 등록</Link>
            </div>
        </div>
        <nav aria-label="중고거래 목록" className="flex flex-wrap gap-2 mb-6">
            {Object.entries(views).map(([key, label]) => <button key={key} onClick={() => move(key)} aria-current={key === view ? 'page' : undefined} className={button + (key === view ? ' bg-[var(--pg-primary)] text-white' : '')}>{label}</button>)}
        </nav>
        {view === 'all' && <form className="flex gap-2 mb-6" onSubmit={event => { event.preventDefault(); move('all', 1, draft); }}>
            <label htmlFor="market-search" className="sr-only">상품 제목 검색</label>
            <input id="market-search" type="search" maxLength={150} value={draft} onChange={event => setDraft(event.target.value)} placeholder="상품 제목을 검색하세요" className="min-w-0 flex-1 rounded-lg border border-gray-300 p-3"/>
            <button className={button}>검색</button>
        </form>}
        {error && !pending && <div role="alert" className="rounded-lg bg-red-50 p-4 mb-4 text-red-800">{error} <button className="underline ml-2" onClick={() => setRevision(value => value + 1)}>다시 조회</button></div>}
        {privateView && !user?.id ? <p className="py-12 text-center"><Link className="text-[var(--pg-primary)] underline" to="/login">로그인</Link> 후 확인할 수 있습니다.</p>
            : loading ? <p role="status" className="py-12 text-center">목록을 불러오는 중입니다.</p>
            : currentData?.content.length === 0 ? <p className="py-12 text-center text-gray-500">표시할 내역이 없습니다.</p>
            : <div className="pg-market-grid">{currentData?.content.map(item => {
                const trade = view === 'buying' || view === 'selling';
                const id = trade ? item.transactionId : (item.id || item.productId);
                const productId = trade ? item.productId : id;
                return <article key={id} className="pg-market-card">
                    {!trade && <Link to={'/market/' + productId} className="pg-market-image" aria-label={`${item.title} 상세 보기`}><ShopMedia src={item.thumbnailUrl} name={item.title}/></Link>}
                    <div className="pg-market-info">
                        <p className="pg-market-status">{trade ? TRADE_STATUS[item.status] : PRODUCT_STATUS[item.status]}</p>
                        <Link to={'/market/' + productId} className="font-semibold text-lg break-words hover:underline">{item.title || item.productTitle}</Link>
                        <p className="font-bold text-xl mt-3">{won(trade ? item.agreedPrice : item.price)}</p>
                        {trade && <><p className="text-sm text-gray-600 mt-3">{view === 'selling' ? '구매자: ' + item.buyerName : '판매자: ' + item.sellerName}</p><p className="text-sm whitespace-pre-wrap break-words mt-2">{item.note}</p><p className="text-sm text-gray-500 mt-2">상품: {PRODUCT_STATUS[item.productStatus]}</p></>}
                        {trade && <div className="flex gap-2 mt-4">
                            {view === 'buying' && ['REQUESTED', 'CONFIRMED'].includes(item.status) && <button className={button} onClick={() => setPending({id, title: item.productTitle, status: 'CANCELED', label: '요청을 취소'})}>취소</button>}
                            {view === 'selling' && item.status === 'REQUESTED' && item.productStatus === 'ACTIVE' && <button className={button} onClick={() => setPending({id, title: item.productTitle, status: 'CONFIRMED', label: '상품을 예약'})}>예약 확정</button>}
                            {view === 'selling' && item.status === 'CONFIRMED' && item.productStatus === 'RESERVED' && <button className={button} onClick={() => setPending({id, title: item.productTitle, status: 'COMPLETED', label: '거래를 완료'})}>거래 완료</button>}
                        </div>}
                    </div>
                </article>;
            })}</div>}
        {currentData && currentData.totalPages > 1 && <nav aria-label="중고거래 페이지" className="flex items-center justify-center gap-4 mt-8">
            <button disabled={page <= 1} className={button} onClick={() => move(view, page - 1)}>이전</button><span>{page} / {currentData.totalPages}</span><button disabled={page >= currentData.totalPages} className={button} onClick={() => move(view, page + 1)}>다음</button>
        </nav>}
        {pending && <MarketDialog title="거래 처리 확인" message={pending.label + '하시겠습니까?'} note="서로 약속한 거래 내용을 확인한 후 진행해 주세요." error={error} busy={busy} onClose={() => setPending(null)} onConfirm={confirm}><p className="font-semibold mt-3 break-words">{pending.title}</p></MarketDialog>}
    </div>;
}
