import {Link} from 'react-router-dom';
import {Minus, Plus, Trash2} from 'lucide-react';
import ShopMedia from './ShopMedia.jsx';

export default function CartItem({item, onDelete, onUpdate, disabled = false}) {
    return <article className="ps-cart-line">
        <Link to={`/shop/product/${item.productId}`} className="ps-cart-image"><ShopMedia src={item.image} name={item.name}/></Link>
        <div className="ps-cart-info"><h2><Link to={`/shop/product/${item.productId}`}>{item.name}</Link></h2><p className="ps-hint">{item.option}</p>
            <div className="ps-stepper"><button aria-label={`${item.name} 수량 줄이기`} disabled={disabled || item.quantity <= 1} onClick={() => onUpdate(item.id,-1)}><Minus size={16} aria-hidden="true"/></button><output aria-label={`${item.name} 수량`}>{item.quantity}</output><button aria-label={`${item.name} 수량 늘리기`} disabled={disabled} onClick={() => onUpdate(item.id,1)}><Plus size={16} aria-hidden="true"/></button></div>
        </div>
        <div className="ps-cart-price">{item.linePrice > item.lineTotal && <del>{item.linePrice.toLocaleString('ko-KR')}원</del>}<strong>{item.lineTotal.toLocaleString('ko-KR')}원</strong>
            <button className="ps-remove" disabled={disabled} aria-label={`${item.name} 삭제`} onClick={() => onDelete(item.id)}><Trash2 size={16} aria-hidden="true"/> 삭제</button></div>
    </article>;
}
