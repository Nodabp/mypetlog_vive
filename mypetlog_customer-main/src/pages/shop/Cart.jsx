import {Link, useNavigate} from 'react-router-dom';
import {useState} from 'react';
import {PawPrint} from 'lucide-react';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import CartItem from '../../components/shop/CartItem.jsx';
import {useCartItems} from '../../hooks/shop/useCartItem.js';
import PlaygroundDialog from '../../components/common/PlaygroundDialog.jsx';
import './shop-playground.css';

export default function Cart() {
    const user = useUserStore(state => state.user);
    const navigate = useNavigate();
    const cart = useCartItems(user?.id);
    const [confirmClear,setConfirmClear] = useState(false);
    const order = async () => {
        const checked = await cart.verify();
        if (checked?.items.length) navigate('/shop/order');
    };
    return <div className="pg-container ps-shop"><header className="ps-page-heading"><p className="ps-eyebrow">YOUR LITTLE FINDS</p><h1>장바구니</h1><p>우리 아이를 위해 고른 작은 취향들.</p></header>
        {!user ? <div className="ps-state"><PawPrint aria-hidden="true"/><p>로그인하고 담아 둔 상품을 확인해 주세요.</p><Link to="/login" className="ps-button">로그인</Link></div>
            : cart.loading ? <div className="ps-state" role="status">장바구니를 불러오고 있어요.</div>
            : cart.error ? <div className="ps-state" role="alert"><p>장바구니를 불러오지 못했어요.</p><button className="ps-button" onClick={() => cart.retry()}>다시 조회</button></div>
            : !cart.items.length ? <div className="ps-state"><PawPrint size={40} aria-hidden="true"/><h2>아직 담아 둔 취향이 없어요</h2><p>우리 아이에게 어울리는 상품을 만나 보세요.</p><Link to="/shop" className="ps-button">펫샵 둘러보기</Link></div>
            : <div className="ps-cart-layout"><section aria-label="담은 상품"><button className="ps-remove" disabled={cart.busy} onClick={()=>setConfirmClear(true)}>전체 비우기</button>{cart.notice && <p className="ps-notice" role="alert">{cart.notice}</p>}{cart.items.map(item => <CartItem key={item.id} item={item} onDelete={cart.deleteCartItem} onUpdate={cart.updateQuantity} disabled={cart.busy}/>)}<Link to="/shop" className="ps-back">← 더 둘러보기</Link></section>
                <aside className="ps-cart-summary"><h2>담아 둔 취향</h2><p>{cart.items.length}종의 상품</p><div className="ps-total"><span>상품 합계</span><strong>{cart.total.toLocaleString('ko-KR')}원</strong></div><p className="ps-hint">쿠폰·포인트와 최종 주문금액은 주문서에서 확인해 주세요.</p><button className="ps-button" disabled={cart.busy || cart.error} onClick={order}>{cart.busy ? '확인 중이에요…' : '주문서로 이동'}</button></aside></div>}
        {confirmClear && <PlaygroundDialog title="장바구니를 비울까요?" busy={cart.busy} onClose={()=>setConfirmClear(false)}><p className="pg-dialog-message">담아 둔 상품을 모두 삭제합니다.</p>{cart.notice&&<p role="alert" className="ps-notice">{cart.notice}</p>}<div className="pg-dialog-actions"><button className="pg-button pg-button-secondary" disabled={cart.busy} onClick={()=>setConfirmClear(false)}>취소</button><button className="pg-button" disabled={cart.busy} onClick={async()=>{if(await cart.deleteAllCart())setConfirmClear(false);}}>{cart.busy?'비우는 중…':'모두 삭제'}</button></div></PlaygroundDialog>}
    </div>;
}
