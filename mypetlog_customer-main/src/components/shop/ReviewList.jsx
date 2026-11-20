import {UserRound, Star} from 'lucide-react';

export default function ReviewList({reviews}) {
    return <div>{reviews.map(review => <article key={review.id} className="ps-review-item">
        <div className="ps-review-meta"><span className="flex items-center gap-2"><UserRound size={18} aria-hidden="true"/>{review.user}</span><span>{review.date}</span></div>
        <div className="ps-review-stars" role="img" aria-label={`별점 ${review.rating}점`}>
            {Array.from({length: Math.min(5, Math.max(0, Math.floor(Number(review.rating) || 0)))}, (_, index) => <Star key={index} size={16} fill="currentColor" aria-hidden="true"/>)}</div>
        {review.image && <img src={review.image} alt="구매자가 올린 상품 사진" className="ps-review-image" loading="lazy"/>}
        <p className="ps-review-comment">{review.comment}</p>
    </article>)}</div>;
}
