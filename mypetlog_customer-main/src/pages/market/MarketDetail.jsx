import PhotoPicker from '../../components/common/PhotoPicker.jsx';
import MarketDialog from './MarketDialog.jsx';
import {useEffect, useRef, useState} from 'react';
import {Link, useLocation, useNavigate, useParams} from 'react-router-dom';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import * as api from '../../api/marketApi/marketApi.js';
import {PRODUCT_STATUS, won} from './marketFormat.js';
import {openMarketChatRoom} from '../../api/marketApi/marketChatApi.js';
import {chatErrorMessage} from './chatModel.js';

const button = 'rounded-lg border border-gray-300 px-4 py-2 hover:bg-[var(--pg-soft)] disabled:opacity-50';
export default function MarketDetail() {
    const {id} = useParams();
    const user = useUserStore(state => state.user);
    return <MarketDetailContent key={`${id}:${user?.id || 'guest'}`} id={id} user={user}/>;
}

function MarketDetailContent({id, user}) {
    const location = useLocation();
    const navigate = useNavigate();
    const [product, setProduct] = useState(null);
    const [images, setImages] = useState([]);
    const [comments, setComments] = useState(null);
    const [commentPage, setCommentPage] = useState(1);
    const [content, setContent] = useState('');
    const [editing, setEditing] = useState(null);
    const [editText, setEditText] = useState('');
    const [favorite, setFavorite] = useState(false);
    const [note, setNote] = useState('');
    const [files, setFiles] = useState([]);
    const [busy, setBusy] = useState(false);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [notice, setNotice] = useState(location.state?.notice || '');
    const [revision, setRevision] = useState(0);
    const [pending, setPending] = useState(null);
    const [photoError, setPhotoError] = useState('');
    const [commentError, setCommentError] = useState('');
    const [favoriteError, setFavoriteError] = useState('');
    const [chatError, setChatError] = useState('');
    const [chatBusy, setChatBusy] = useState(false);
    const lock = useRef(false);
    const own = user?.id && Number(user.id) === Number(product?.sellerId);
    useEffect(() => {
        let active = true;
        setLoading(true); setError('');
        Promise.allSettled([api.getMarketProduct(id), api.getMarketImages(id), api.getMarketComments(id, commentPage), user?.id ? api.getMarketFavorite(id) : Promise.resolve(null)])
            .then(([itemResult, photosResult, repliesResult, likedResult]) => {
                if (!active) return;
                if (itemResult.status === 'rejected') throw itemResult.reason;
                if (!itemResult.value?.id) throw new Error('판매글 응답을 확인할 수 없습니다.');
                setProduct(itemResult.value);
                const photos = photosResult.status === 'fulfilled' && Array.isArray(photosResult.value) ? photosResult.value : null;
                const replies = repliesResult.status === 'fulfilled' && Array.isArray(repliesResult.value?.content) && Number.isSafeInteger(repliesResult.value.totalPages) && repliesResult.value.totalPages >= 0 ? repliesResult.value : null;
                const liked = likedResult.status === 'fulfilled' && typeof likedResult.value?.favorited === 'boolean' ? likedResult.value.favorited : null;
                setImages(photos || []); setPhotoError(photos ? '' : '상품 사진을 불러오지 못했습니다.');
                setComments(replies); setCommentError(replies ? '' : '댓글을 불러오지 못했습니다.');
                setFavorite(liked); setFavoriteError(user?.id && liked === null ? '찜 상태를 확인하지 못했습니다.' : '');
                if (replies && commentPage > Math.max(1, replies.totalPages)) setCommentPage(Math.max(1, replies.totalPages));
            }).catch(reason => { if (active) { setError(api.marketError(reason)); setProduct(null); } })
            .finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [id, user?.id, commentPage, revision]);
    const act = async (operation, success) => {
        if (lock.current) return;
        lock.current = true;
        setBusy(true); setError(''); setNotice('');
        try { await operation(); setNotice(success || '처리했습니다.'); setPending(null); setRevision(value => value + 1); }
        catch (reason) { setError(api.marketError(reason)); }
        finally { lock.current = false; setBusy(false); }
    };
    const openChat = async () => {
        if (!user?.id) { navigate('/login', {state: {from: location.pathname}}); return; }
        if (chatBusy) return;
        setChatBusy(true); setChatError('');
        try { const room = await openMarketChatRoom(id); navigate('/market/chats/' + encodeURIComponent(room.roomCode)); }
        catch (reason) { setChatError(chatErrorMessage(reason, 'open')); setChatBusy(false); }
    };
    const chatButton = !own && <div><button type="button" disabled={chatBusy} className={button + ' bg-[var(--pg-primary)] text-[var(--pg-on-primary)] border-[var(--pg-primary)] hover:bg-[var(--pg-primary)]'} onClick={openChat}>{chatBusy ? '채팅방 여는 중…' : '채팅하기'}</button>{chatError && <p role="alert" className="text-sm text-red-800 mt-2">{chatError}</p>}</div>;
    const confirm = () => {
        if (pending.type === 'request') return act(async () => { await api.requestMarketTrade(id, note.trim()); navigate('/market?view=buying&page=1'); }, '거래를 요청했습니다.');
        if (pending.type === 'product') return act(async () => { await api.deleteMarketProduct(id); navigate('/market?view=mine&page=1'); }, '판매글을 삭제했습니다.');
        if (pending.type === 'images') return act(() => api.deleteMarketImages(id), '상품 사진을 삭제했습니다.');
        if (pending.type === 'comment') return act(() => api.deleteMarketComment(pending.id), '댓글을 삭제했습니다.');
    };
    const sendComment = event => {
        event.preventDefault();
        if (!content.trim()) return;
        act(async () => { await api.addMarketComment(id, content.trim()); setContent(''); setCommentPage(Math.max(1, Math.ceil(((comments?.totalElements || 0) + 1) / 20))); }, '댓글을 등록했습니다.');
    };
    const saveComment = () => {
        if (!editText.trim()) return;
        act(async () => { await api.editMarketComment(editing, editText.trim()); setEditing(null); }, '댓글을 수정했습니다.');
    };
    const partialError = message => message && <p role="alert" className="bg-red-50 text-red-800 p-4 rounded-lg mt-4">{message} <button type="button" className="underline" disabled={busy} onClick={() => setRevision(value => value + 1)}>다시 조회</button></p>;
    return <div className="pg-page pg-form-page">
        <Link to="/market" className="text-[var(--pg-primary)]">← 중고거래 목록</Link>
        {notice && <p role="status" className="bg-[var(--pg-soft)] rounded-lg p-4 mt-5">{notice}</p>}
        {error && !pending && <div role="alert" className="bg-red-50 text-red-800 p-4 rounded-lg mt-5">{error} <button onClick={() => { setPending(null); setRevision(value => value + 1); }} className="underline">다시 조회</button></div>}
        {loading ? <p role="status" className="py-12">판매글을 불러오는 중입니다.</p> : product && (product.status !== 'HIDDEN' || own) && <>
            <div className="flex flex-wrap justify-between items-start gap-4 mt-6">
                <div><p className="text-[var(--pg-primary)]">{PRODUCT_STATUS[product.status]}</p><h1 className="text-3xl font-bold mt-2 break-words">{product.title}</h1><p className="text-gray-600 mt-2">판매자 {product.sellerName}</p></div>
                {own && <div className="flex flex-wrap gap-2"><Link className={button} to={'/market/' + id + '/edit'}>수정</Link><button disabled={busy} className={button} onClick={() => setPending({type: 'product', label: '판매글을 삭제'})}>삭제</button><Link className={button} to="/market?view=selling&page=1">받은 요청</Link></div>}
            </div>
            {partialError(photoError)}
            {images.length > 0 && <div className="grid sm:grid-cols-2 gap-3 mt-6">{images.map((image, index) => <img key={image.id || image.storagePath} src={image.publicUrl} alt={'상품 사진 ' + (index + 1)} className="w-full rounded-xl object-contain max-h-96 bg-gray-50"/>)}</div>}
            <p className="font-bold text-3xl my-6">{won(product.price)}</p>
            <p className="whitespace-pre-wrap break-words leading-relaxed py-4 border-y border-gray-200">{product.description || '등록된 설명이 없습니다.'}</p>
            <p className="text-sm text-gray-500 mt-3">상품 상태: {{NEW: '새 상품', LIKE_NEW: '거의 새 상품', USED: '사용한 상품'}[product.conditionGrade] || '미입력'} · 판매자와 직접 거래하며 앱 결제를 진행하지 않습니다.</p>
            {user?.id ? <div className="mt-6 space-y-4">
                {chatButton}
                {!own && <>{partialError(favoriteError)}<button disabled={busy || favorite === null} className={button} aria-pressed={favorite ?? undefined} onClick={() => act(() => api.setMarketFavorite(id, !favorite), favorite ? '찜을 취소했습니다.' : '찜했습니다.')}>{favorite === null ? '찜 상태 확인 필요' : favorite ? '찜 취소' : '찜하기'}</button></>}
                {!own && product.status === 'ACTIVE' && <section className="p-5 rounded-xl bg-[var(--pg-soft)]"><h2 className="font-bold">직거래 요청</h2><label className="block text-sm mt-3">판매자에게 남길 말<textarea maxLength={400} rows={3} value={note} onChange={event => setNote(event.target.value)} className="w-full border border-gray-300 rounded-lg p-3 bg-white mt-2"/></label><button disabled={busy} className={button + ' mt-3'} onClick={() => setPending({type: 'request', label: '이 상품의 직거래를 요청'})}>거래 요청</button><p className="text-sm text-gray-600 mt-3">판매자가 예약을 확정합니다. 내 구매 요청에서 취소할 수 있습니다.</p></section>}
                {own && <section className="border border-gray-200 rounded-xl p-5"><h2 className="font-bold">상품 사진 관리</h2><div className="mt-3"><PhotoPicker files={files} onChange={setFiles} disabled={busy} label="추가할 사진"/></div><div className="flex flex-wrap gap-2 mt-4"><button disabled={busy || files.length === 0} className={button} onClick={() => act(async () => { await api.uploadMarketImages(id, files); setFiles([]); }, '사진을 추가했습니다.')}>선택한 사진 추가</button>{images.length > 0 && <button disabled={busy} className={button} onClick={() => setPending({type: 'images', label: '상품 사진 전체를 삭제'})}>사진 전체 삭제</button>}</div></section>}
            </div> : <div className="mt-6 space-y-3">{chatButton}<p><Link className="text-[var(--pg-primary)] underline" to="/login" state={{from: location.pathname}}>로그인</Link> 후 찜·채팅·거래 요청·댓글을 이용할 수 있습니다.</p></div>}
            <section className="mt-10"><h2 className="text-xl font-bold">{comments ? `댓글 ${comments.totalElements}개` : '댓글'}</h2>
                {partialError(commentError)}
                {user?.id && <form onSubmit={sendComment} className="my-5"><label className="block">댓글 작성<textarea required maxLength={1000} rows={3} value={content} onChange={event => setContent(event.target.value)} className="w-full border border-gray-300 rounded-lg p-3 mt-2"/></label><button disabled={busy || !content.trim()} className={button + ' mt-2'}>댓글 등록</button></form>}
                <ul className="divide-y divide-gray-200">{comments?.content.map(comment => <li key={comment.id} className="py-4"><p className="font-semibold">{comment.authorName}</p>{editing === comment.id ? <div><label className="sr-only" htmlFor="market-edit-comment">수정할 댓글</label><textarea id="market-edit-comment" maxLength={1000} value={editText} onChange={event => setEditText(event.target.value)} className="border border-gray-300 w-full rounded-lg p-3 mt-2"/><button disabled={busy || !editText.trim()} className={button} onClick={saveComment}>저장</button><button disabled={busy} className={button + ' ml-2'} onClick={() => setEditing(null)}>취소</button></div> : <p className="whitespace-pre-wrap break-words mt-2">{comment.content}</p>}
                    {Number(comment.authorId) === Number(user?.id) && editing !== comment.id && <div className="flex gap-3 mt-2"><button disabled={busy} className="text-sm text-[var(--pg-primary)]" onClick={() => { setEditing(comment.id); setEditText(comment.content); }}>수정</button><button disabled={busy} className="text-sm text-red-700" onClick={() => setPending({type: 'comment', id: comment.id, label: '댓글을 삭제'})}>삭제</button></div>}</li>)}</ul>
                {comments?.totalPages > 1 && <div className="flex gap-4 justify-center mt-5"><button disabled={commentPage <= 1} className={button} onClick={() => setCommentPage(value => value - 1)}>이전 댓글</button><span>{commentPage} / {comments.totalPages}</span><button disabled={commentPage >= comments.totalPages} className={button} onClick={() => setCommentPage(value => value + 1)}>다음 댓글</button></div>}
            </section>
        </>}
        {pending && <MarketDialog title="처리 확인" message={pending.label + '하시겠습니까?'} note={pending.type === 'product' ? '거래 이력이 있는 상품은 삭제할 수 없습니다.' : undefined} error={error} busy={busy} onClose={() => setPending(null)} onConfirm={confirm}><p className="font-semibold mt-3 break-words">{product?.title}</p>{pending.type === 'request' && <p>{won(product?.price)}</p>}</MarketDialog>}
    </div>;
}
