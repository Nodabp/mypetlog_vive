import {useEffect, useState} from 'react';
import {Link, useLocation, useSearchParams} from 'react-router-dom';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import {listMarketChatRooms} from '../../api/marketApi/marketChatApi.js';
import {chatErrorMessage, chatTime} from './chatModel.js';
import {PRODUCT_STATUS} from './marketFormat.js';
import ChatThumb from './ChatThumb.jsx';

const PAGE_SIZE = 20;
const LIST_REFRESH = 15000;
const button = 'rounded-lg border border-[var(--pg-line)] px-4 py-2 hover:bg-[var(--pg-soft)] disabled:opacity-50';

function pageParam(value) {
    const page = Number(value);
    return Number.isSafeInteger(page) && page >= 1 ? page : 1;
}

export default function MarketChatList() {
    const user = useUserStore(state => state.user);
    const location = useLocation();
    const [params, setParams] = useSearchParams();
    const page = pageParam(params.get('page'));
    const [data, setData] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [revision, setRevision] = useState(0);

    useEffect(() => {
        if (!user?.id) return;
        let active = true;
        const load = background => listMarketChatRooms(page, PAGE_SIZE)
            .then(result => {
                if (!active) return;
                if (result.totalPages > 0 && page > result.totalPages) { setParams({page: result.totalPages}, {replace: true}); return; }
                setData(result); setError('');
            })
            .catch(reason => { if (active && !background) setError(chatErrorMessage(reason, 'list')); })
            .finally(() => { if (active) setLoading(false); });
        load(false);
        // 목록은 가볍게 주기 갱신하고, 탭이 보일 때만 요청한다.
        const timer = setInterval(() => { if (document.visibilityState === 'visible') load(true); }, LIST_REFRESH);
        return () => { active = false; clearInterval(timer); };
    }, [user?.id, page, revision, setParams]);

    if (!user?.id) return <div className="pg-page">
        <h1>채팅</h1>
        <p><Link className="text-[var(--pg-primary)] underline" to="/login" state={{from: location.pathname + location.search}}>로그인</Link> 후 채팅 목록을 확인할 수 있습니다.</p>
    </div>;

    return <div className="pg-page">
        <Link to="/market" className="text-[var(--pg-primary)]">← 동네마켓</Link>
        <h1 className="mt-4">채팅</h1>
        <p className="text-[var(--pg-sub)] -mt-4 mb-6">동네마켓 상품으로 시작한 1:1 대화입니다.</p>
        {error && <p role="alert" className="bg-red-50 text-red-800 p-4 rounded-lg mb-5">{error} <button type="button" className="underline" onClick={() => { setLoading(true); setRevision(value => value + 1); }}>다시 조회</button></p>}
        {loading && !data ? <p role="status" className="py-12">채팅 목록을 불러오는 중입니다.</p>
            : data && data.content.length === 0 ? <div className="py-12 text-center text-[var(--pg-sub)]"><p>아직 채팅이 없습니다.</p><Link to="/market" className="text-[var(--pg-primary)] underline mt-3 inline-block">상품 둘러보기</Link></div>
            : data && <ul className="divide-y divide-[var(--pg-line)] border-y border-[var(--pg-line)]">{data.content.map(room => {
                const last = room.lastMessage;
                return <li key={room.roomCode}>
                    <Link to={'/market/chats/' + encodeURIComponent(room.roomCode)} className="flex gap-4 items-center py-4 px-2 hover:bg-[var(--pg-soft)] rounded-lg">
                        <ChatThumb src={room.product?.thumbnailUrl}/>
                        <span className="min-w-0 flex-1">
                            <span className="flex items-baseline gap-2"><strong className="truncate">{room.counterpart?.nickname || '알 수 없는 사용자'}</strong><span className="text-xs text-[var(--pg-sub)] shrink-0">{room.myRole === 'SELLER' ? '구매자' : '판매자'}</span></span>
                            <span className="block text-sm text-[var(--pg-sub)] truncate">{room.product ? `${PRODUCT_STATUS[room.product.status] ? `[${PRODUCT_STATUS[room.product.status]}] ` : ''}${room.product.title}` : '상품 정보 없음'}</span>
                            <span className="block truncate mt-1">{last ? (last.mine ? '나: ' : '') + last.content : '아직 메시지가 없습니다.'}</span>
                        </span>
                        <span className="flex flex-col items-end gap-2 shrink-0">
                            <span className="text-xs text-[var(--pg-sub)]">{chatTime(last?.createdAt || room.createdAt)}</span>
                            {room.unreadCount > 0 && <span className="min-w-6 h-6 px-2 rounded-full bg-[var(--pg-primary)] text-[var(--pg-on-primary)] text-xs flex items-center justify-center" aria-label={`안 읽은 메시지 ${room.unreadCount}개`}>{room.unreadCount > 99 ? '99+' : room.unreadCount}</span>}
                        </span>
                    </Link>
                </li>;
            })}</ul>}
        {data && data.totalPages > 1 && <nav aria-label="채팅 목록 페이지" className="flex items-center justify-center gap-4 mt-8">
            <button disabled={page <= 1} className={button} onClick={() => setParams({page: page - 1})}>이전</button><span>{page} / {data.totalPages}</span><button disabled={page >= data.totalPages} className={button} onClick={() => setParams({page: page + 1})}>다음</button>
        </nav>}
    </div>;
}
