import {Link} from 'react-router-dom';
import ShopMedia from './ShopMedia.jsx';

export default function ProductCard({product, search = ''}) {
    const price = product.finalPrice ?? product.price;
    const soldOut = product.stock === 0 || (product.options?.length > 0 && product.options.every(option => option.stock === 0));
    return <article className="ps-card">
        <Link to={`/shop/product/${product.id}`} state={{shopSearch: search}} className="ps-card-media" aria-label={`${product.name} 상세 보기`}>
            <ShopMedia src={product.imageUrls?.[0] || product.thumbnailUrl} name={product.name}/>
            {soldOut && <span className="ps-sold-out">품절</span>}
        </Link>
        <p className="ps-category">{product.categoryName || '펫샵'}</p>
        <h2><Link to={`/shop/product/${product.id}`} state={{shopSearch: search}}>{product.name}</Link></h2>
        <div className="ps-card-price"><strong>{typeof price === 'number' ? `${price.toLocaleString('ko-KR')}원` : '가격 확인 필요'}</strong>
            {price < product.price && <del>{product.price.toLocaleString('ko-KR')}원</del>}</div>
    </article>;
}
