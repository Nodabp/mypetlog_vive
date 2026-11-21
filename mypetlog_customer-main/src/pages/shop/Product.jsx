import {Link, useLocation, useNavigate, useParams} from 'react-router-dom';
import {useRef, useState} from 'react';
import {ArrowLeft, ShoppingBag, Minus, Plus} from 'lucide-react';
import {useProduct} from '../../hooks/shop/useProduct.js';
import {useProductReview} from '../../hooks/shop/useProductReview.js';
import {useUserStore} from '../../hooks/store/useUserStore.js';
import {addToCart} from '../../api/shopApi/shopCartItemApi.js';
import ReviewList from '../../components/shop/ReviewList.jsx';
import ReviewForm from '../../components/shop/ReviewForm.jsx';
import ShopMedia from '../../components/shop/ShopMedia.jsx';
import {getWholeWonPercentageDiscount} from './paymentOptions.js';
import './shop-playground.css';

export default function Product() {
    const {id} = useParams();
    const {product, status, retry} = useProduct(Number(id));
    const location = useLocation();
    const search = typeof location.state?.shopSearch === 'string' ? location.state.shopSearch : '';
    const back = `/shop${search ? `?${search}` : ''}`;
    return <div className="pg-container ps-shop">
        <Link to={back} className="ps-back"><ArrowLeft size={17} aria-hidden="true"/> 펫샵으로 돌아가기</Link>
        {status === 'loading' ? <div className="ps-state" role="status">상품을 불러오고 있어요.</div>
            : status === 'missing' ? <div className="ps-state"><h1>상품을 찾을 수 없어요</h1><Link to={back} className="ps-button">다른 상품 둘러보기</Link></div>
            : status === 'error' ? <div className="ps-state" role="alert"><h1>상품을 불러오지 못했어요</h1><button className="ps-button" onClick={retry}>다시 시도</button></div>
            : <ProductContent key={product.id} product={product}/>}
    </div>;
}

function ProductContent({product}) {
    const userId = useUserStore(state => state.user?.id);
    const navigate = useNavigate();
    const {reviews, status: reviewStatus, retry: retryReviews, submitReview, page, totalPages, changePage, submitting: reviewSubmitting} = useProductReview(product.id, userId);
    const [optionId, setOptionId] = useState('');
    const [quantity, setQuantity] = useState(1);
    const [imageIndex, setImageIndex] = useState(0);
    const [pending, setPending] = useState(false);
    const [notice, setNotice] = useState(null);
    const lock = useRef(false);
    const options = product.options ?? [];
    const option = options.find(item => item.id === Number(optionId));
    const stock = options.length ? Math.min(product.stock ?? Infinity, option?.stock ?? 0) : product.stock;
    const soldOut = product.stock === 0 || (options.length > 0 && options.every(item => item.stock === 0));
    const validQuantity = Number.isSafeInteger(quantity) && quantity > 0 && quantity <= stock;
    const available = product.active && !soldOut && (!options.length || option) && validQuantity;
    const combinedPrice = (product.price ?? 0) + (option?.priceDiff ?? 0);
    let price = combinedPrice;
    if (product.discountType === 'PERCENT' && product.discountRate) price -= getWholeWonPercentageDiscount(combinedPrice, product.discountRate);
    else if (product.discountType === 'FIXED' && product.discountAmount) price -= Math.min(combinedPrice, Math.max(0, product.discountAmount));
    const images = product.imageUrls?.length ? product.imageUrls : product.thumbnailUrl ? [product.thumbnailUrl] : [];
    const add = async (goToCart = false) => {
        if (lock.current || !available) return;
        if (!userId) {
            setNotice({error: true, text: '장바구니에 담으려면 로그인해 주세요.', login: true});
            return;
        }
        lock.current = true;
        setPending(true);
        setNotice(null);
        try {
            const response = await addToCart({userId, productId: product.id, quantity, optionId: option?.id ?? null});
            if (!response.success) throw new Error('Cart rejected');
            if (goToCart) navigate('/shop/cart');
            else setNotice({text: '장바구니에 담았어요.', added: true});
        } catch {
            setNotice({error: true, text: '담기 결과를 확인하지 못했어요. 장바구니를 확인한 뒤 다시 시도해 주세요.', check: true});
        } finally {
            lock.current = false;
            setPending(false);
        }
    };
    const buttonLabel = !product.active ? '판매가 종료된 상품이에요' : soldOut ? '품절된 상품이에요' : options.length && !option ? '옵션을 선택해 주세요' : !validQuantity ? '구매 가능한 수량을 확인해 주세요' : '장바구니에 담기';
    return <>
        <div className="ps-detail">
            <section aria-label="상품 이미지"><div className="ps-detail-media"><ShopMedia src={images[imageIndex]} name={product.name} lazy={false}/></div>
                {images.length > 1 && <div className="ps-thumbnails">{images.map((src, index) => <button key={`${src}-${index}`} aria-label={`상품 사진 ${index + 1}`} aria-pressed={index === imageIndex} onClick={() => setImageIndex(index)}><ShopMedia src={src} name=""/></button>)}</div>}
            </section>
            <section className="ps-detail-info" aria-labelledby="ps-product-title"><p className="ps-eyebrow">{product.categoryName || 'FOR YOUR LITTLE FRIEND'}</p><h1 id="ps-product-title">{product.name}</h1>
                <p className="ps-description">{product.description || '상품 설명을 준비하고 있어요.'}</p>
                <div className="ps-unit-price">{price < combinedPrice && <del>{combinedPrice.toLocaleString('ko-KR')}원</del>}<strong>{price.toLocaleString('ko-KR')}원</strong><span>1개 기준</span></div>
                {options.length > 0 && <label className="ps-option" htmlFor="ps-option">옵션<select id="ps-option" value={optionId} disabled={pending} onChange={event => {setOptionId(event.target.value); setQuantity(1); setNotice(null);}}><option value="">옵션을 선택해 주세요</option>{options.map(item => <option key={item.id} value={item.id} disabled={item.stock === 0}>{item.name}{item.priceDiff ? ` (${item.priceDiff > 0 ? '+' : ''}${item.priceDiff.toLocaleString('ko-KR')}원)` : ''}{item.stock === 0 ? ' · 품절' : ''}</option>)}</select></label>}
                <div className="ps-quantity-row"><label htmlFor="ps-quantity">수량</label><div className="ps-stepper"><button aria-label="수량 줄이기" disabled={pending || quantity <= 1} onClick={() => {setQuantity(value => Math.max(1, Number(value) - 1)); setNotice(null);}}><Minus size={16} aria-hidden="true"/></button><input id="ps-quantity" type="number" min="1" max={Number.isFinite(stock) ? stock : undefined} value={quantity} disabled={pending || soldOut} onChange={event => {setQuantity(event.target.value === '' ? '' : Number(event.target.value)); setNotice(null);}} onBlur={() => {if (!Number.isSafeInteger(quantity) || quantity < 1) setQuantity(1);}}/><button aria-label="수량 늘리기" disabled={pending || !validQuantity || quantity >= stock} onClick={() => {setQuantity(value => value + 1); setNotice(null);}}><Plus size={16} aria-hidden="true"/></button></div></div>
                {!soldOut && option && stock > 0 && <p className="ps-hint">선택한 구성은 최대 {stock.toLocaleString('ko-KR')}개까지 담을 수 있어요.</p>}
                {!validQuantity && !soldOut && (!options.length || option) && <p className="ps-hint" role="status">수량은 1부터 {stock ?? 0}까지의 정수로 입력해 주세요.</p>}
                <div className="ps-total"><span>상품 금액</span><strong>{options.length && !option ? '옵션 선택 필요' : validQuantity ? `${(price * quantity).toLocaleString('ko-KR')}원` : '수량 확인 필요'}</strong></div>
                <p className="ps-hint">쿠폰·포인트와 최종 주문금액은 주문서에서 확인해 주세요.</p>
                <div className="ps-purchase-actions"><button className="ps-button" disabled={!available || pending} onClick={() => add()}><ShoppingBag size={18} aria-hidden="true"/>{pending ? '담는 중이에요…' : buttonLabel}</button><button className="ps-button ps-secondary" disabled={!available || pending} onClick={() => add(true)}>담고 장바구니로</button></div>
                {notice && <div className={`ps-notice${notice.error ? ' ps-error' : ''}`} role={notice.error ? 'alert' : 'status'}><p>{notice.text}</p>{(notice.added || notice.check) && <Link to="/shop/cart">장바구니 확인하기 →</Link>}{notice.login && <Link to="/login" state={{from: `/shop/product/${product.id}`}}>로그인하기 →</Link>}</div>}
            </section>
        </div>
        <section className="ps-reviews" aria-labelledby="ps-reviews-title"><h2 id="ps-reviews-title">함께 써 본 이야기</h2>
            {reviewStatus === 'loading' ? <p className="ps-review-state" role="status">이야기를 불러오고 있어요.</p>
                : reviewStatus === 'error' ? <div className="ps-review-state" role="alert"><p>이야기를 불러오지 못했어요.</p><button className="ps-button ps-secondary" onClick={retryReviews}>다시 시도</button></div>
                : reviews.length === 0 ? <p className="ps-review-state">아직 등록된 이야기가 없어요.</p> : <ReviewList reviews={reviews}/>}
            {totalPages > 1 && <nav aria-label="상품 리뷰 페이지" className="flex items-center justify-center gap-4 my-5">
                <button type="button" className="ps-button ps-secondary" disabled={reviewSubmitting || reviewStatus === 'loading' || page <= 1} onClick={() => changePage(page - 1)}>이전 리뷰</button>
                <span aria-live="polite">{page} / {totalPages}</span>
                <button type="button" className="ps-button ps-secondary" disabled={reviewSubmitting || reviewStatus === 'loading' || page >= totalPages} onClick={() => changePage(page + 1)}>다음 리뷰</button>
            </nav>}
            <ReviewForm onSubmit={submitReview}/></section>
    </>;
}
