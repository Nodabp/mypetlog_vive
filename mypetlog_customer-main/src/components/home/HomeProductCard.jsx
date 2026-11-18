import {useState} from 'react';
import {Link} from 'react-router-dom';
import {PawPrint} from 'lucide-react';

function ProductMedia({src, name}) {
    const [failed, setFailed] = useState(false);
    return src && !failed ? <img src={src} alt={name} loading="lazy" decoding="async" onError={()=>setFailed(true)}/> : <div className="pg-image-fallback"><PawPrint size={32} aria-hidden="true"/><span>사진을 준비하고 있어요</span></div>;
}

export default function HomeProductCard({product, index}) {
    const price = product.discountAmount ? product.finalPrice : product.price;
    const amount = typeof price === 'number' && Number.isFinite(price) && price >= 0 ? `${price.toLocaleString('ko-KR')}원` : '가격 확인 필요';
    const src = product.imageUrls?.[0];
    return <article className="pg-product">
        <Link to={`/shop/product/${product.id}`} aria-label={`${product.name} 상세 보기`} className={`pg-product-media pg-product-tone-${index % 3}`}><ProductMedia key={src || 'empty'} src={src} name={product.name}/></Link>
        <p className="pg-product-category">{product.categoryName || '우리 아이의 작은 취향'}</p>
        <h3><Link to={`/shop/product/${product.id}`}>{product.name}</Link></h3>
        <div className="pg-product-price"><span>{amount}</span>{product.discountAmount > 0 && typeof product.price === 'number' && <del>{product.price.toLocaleString('ko-KR')}원</del>}</div>
    </article>;
}
