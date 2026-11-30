import {useEffect, useLayoutEffect, useRef, useState} from 'react';
import {Link, useLocation, useParams} from 'react-router-dom';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import {useMarketChatRoom} from '../../hooks/market/useMarketChatRoom.js';
import {chatTime, MAX_CHAT_CONTENT} from './chatModel.js';
import {PRODUCT_STATUS} from './marketFormat.js';
import ChatThumb from './ChatThumb.jsx';

const button = 'rounded-lg border border-[var(--pg-line)] px-4 py-2 hover:bg-[var(--pg-soft)] disabled:opacity-50';
const NEAR_TOP = 60;
const NEAR_BOTTOM = 120;

export default function MarketChatRoom() {
    const {roomCode} = useParams();
    const user = useUserStore(state => state.user);
    const location = useLocation();
    if (!user?.id) return <div className="pg-page">
        <h1>채팅</h1>
        <p><Link className="text-[var(--pg-primary)] underline" to="/login" state={{from: location.pathname}}>로그인</Link> 후 대화를 확인할 수 있습니다.</p>
    </div>;
    return <ChatRoomContent key={`${roomCode}:${user.id}`} roomCode={roomCode}/>;
}

function ChatRoomContent({roomCode}) {
    const chat = useMarketChatRoom(roomCode);
    const {room, messages, hasOlder, status, error, olderLoading, olderError, liveError, sendError, loadOlder} = chat;
    const [text, setText] = useState('');
    const scroller = useRef(null);
    const anchor = useRef(null);
    const nearBottom = useRef(true);
    const lastKey = useRef(null);

    const requestOlder = () => {
        const box = scroller.current;
        if (!box || !hasOlder || olderLoading) return;
        anchor.current = {height: box.scrollHeight, top: box.scrollTop};
        loadOlder().then(added => { if (!added) anchor.current = null; });
    };

    const onScroll = () => {
        const box = scroller.current;
        if (!box) return;
        nearBottom.current = box.scrollHeight - box.scrollTop - box.clientHeight < NEAR_BOTTOM;
        if (box.scrollTop < NEAR_TOP) requestOlder();
    };

    // 이전 메시지를 앞에 붙이면 보던 위치를 유지하고, 새 메시지가 끝에 붙으면 아래로 내린다.
    useLayoutEffect(() => {
        const box = scroller.current;
        if (!box || !messages.length) return;
        const last = messages[messages.length - 1];
        const key = last.id ?? last.clientMessageId;
        if (anchor.current) {
            box.scrollTop = box.scrollHeight - anchor.current.height + anchor.current.top;
            anchor.current = null;
        }
        if (key !== lastKey.current) {
            if (lastKey.current === null || nearBottom.current || last.mine) box.scrollTop = box.scrollHeight;
            lastKey.current = key;
        }
    }, [messages]);

    // 첫 화면이 스크롤 없이 꽉 차지 않으면 이전 메시지를 더 받아 위로 스크롤할 수 있게 한다.
    useEffect(() => {
        const box = scroller.current;
        if (status === 'ready' && box && hasOlder && !olderLoading && !olderError && box.scrollHeight <= box.clientHeight) requestOlder();
    });

    const submit = event => {
        event.preventDefault();
        if (chat.send(text)) setText('');
    };

    const onKeyDown = event => {
        if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) submit(event);
    };

    if (status === 'loading') return <div className="pg-page"><p role="status" className="py-12">채팅방을 불러오는 중입니다.</p></div>;
    if (status === 'error') return <div className="pg-page">
        <Link to="/market/chats" className="text-[var(--pg-primary)]">← 채팅 목록</Link>
        <div role="alert" className="bg-red-50 text-red-800 p-4 rounded-lg mt-5">{error?.message}
            {error?.status !== 404 && <> <button type="button" className="underline" onClick={chat.reload}>다시 조회</button></>}
        </div>
    </div>;

    const product = room.product;
    const length = text.trim().length;
    return <div className="pg-page">
        <Link to="/market/chats" className="text-[var(--pg-primary)]">← 채팅 목록</Link>
        <header className="flex items-center gap-4 mt-4 pb-4 border-b border-[var(--pg-line)]">
            <ChatThumb src={product?.thumbnailUrl} size="w-14 h-14"/>
            <div className="min-w-0 flex-1">
                <p className="font-semibold text-lg">{room.counterpart?.nickname || '알 수 없는 사용자'}<span className="text-sm text-[var(--pg-sub)] font-normal ml-2">{room.myRole === 'SELLER' ? '구매자' : '판매자'}</span></p>
                {product ? <Link to={'/market/' + product.id} className="block text-sm text-[var(--pg-sub)] truncate hover:underline">{PRODUCT_STATUS[product.status] ? `[${PRODUCT_STATUS[product.status]}] ` : ''}{product.title}</Link>
                    : <p className="text-sm text-[var(--pg-sub)]">상품 정보 없음</p>}
            </div>
        </header>
        {product?.status === 'SOLD' && <p className="text-sm bg-[var(--pg-soft)] rounded-lg p-3 mt-3">판매가 끝난 상품입니다. 이전 대화는 계속 확인할 수 있습니다.</p>}
        {liveError && <p role="status" className="text-sm text-red-800 mt-3">새 메시지를 확인하지 못했습니다. 자동으로 다시 시도합니다. ({liveError})</p>}

        <div ref={scroller} onScroll={onScroll} className="h-[60vh] min-h-72 overflow-y-auto py-4 flex flex-col gap-3" aria-label="대화 내용" role="log" aria-live="polite">
            {hasOlder && <div className="text-center">{olderLoading ? <span role="status" className="text-sm text-[var(--pg-sub)]">이전 메시지를 불러오는 중…</span>
                : <button type="button" className="text-sm text-[var(--pg-primary)] underline" onClick={requestOlder}>이전 메시지 보기</button>}</div>}
            {olderError && <p role="alert" className="text-sm text-red-800 text-center">{olderError}</p>}
            {!messages.length && <p className="text-center text-[var(--pg-sub)] my-auto">첫 메시지를 보내 대화를 시작해 보세요.</p>}
            {messages.map(message => <MessageBubble key={message.id ?? message.clientMessageId} message={message} onRetry={chat.retry} onDiscard={chat.discard}/>)}
        </div>

        <form onSubmit={submit} className="border-t border-[var(--pg-line)] pt-4">
            <label htmlFor="market-chat-input" className="sr-only">메시지</label>
            <div className="flex gap-2 items-end">
                <textarea id="market-chat-input" rows={2} maxLength={MAX_CHAT_CONTENT} value={text} onChange={event => setText(event.target.value)} onKeyDown={onKeyDown}
                          placeholder="메시지를 입력하세요 (Enter 전송, Shift+Enter 줄바꿈)" className="flex-1 w-full"/>
                <button type="submit" disabled={!length} className="rounded-lg px-5 py-2 bg-[var(--pg-primary)] text-[var(--pg-on-primary)] disabled:opacity-50">보내기</button>
            </div>
            <p className="flex justify-between text-xs text-[var(--pg-sub)] mt-2">
                <span role="alert" className="text-red-800">{sendError}</span><span>{text.length} / {MAX_CHAT_CONTENT}</span>
            </p>
        </form>
    </div>;
}

function MessageBubble({message, onRetry, onDiscard}) {
    const mine = message.mine;
    let state = null;
    if (mine) {
        if (message.status === 'sending') state = '전송 중…';
        else if (message.status === 'failed') state = <span className="text-red-800">전송 실패 <button type="button" className={button + ' !py-0 !min-h-0 text-xs'} onClick={() => onRetry(message.clientMessageId)}>다시 보내기</button> <button type="button" className="underline" onClick={() => onDiscard(message.clientMessageId)}>삭제</button></span>;
        else state = message.readAt ? <span className="text-[var(--pg-primary)]">읽음</span> : '안 읽음';
    }
    return <div className={'flex flex-col max-w-[80%] ' + (mine ? 'self-end items-end' : 'self-start items-start')}>
        {!mine && <span className="text-xs text-[var(--pg-sub)] mb-1">{message.senderNickname}</span>}
        <p className={'whitespace-pre-wrap break-words rounded-2xl px-4 py-2 ' + (mine ? 'bg-[var(--pg-primary)] text-[var(--pg-on-primary)]' : 'bg-[var(--pg-soft)]') + (message.id == null ? ' opacity-70' : '')}>{message.content}</p>
        <span className="text-xs text-[var(--pg-sub)] mt-1 flex gap-2 items-center">{state}<time dateTime={message.createdAt}>{chatTime(message.createdAt)}</time></span>
    </div>;
}
