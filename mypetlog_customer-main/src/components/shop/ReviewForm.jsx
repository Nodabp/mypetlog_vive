import {useId, useMemo, useState} from "react";
import PhotoPicker from "../common/PhotoPicker.jsx";
import {PiStarFill} from "react-icons/pi";

export default function ReviewForm({onSubmit}) {
    const [submitting, setSubmitting] = useState(false);
    const commentId = useId();
    const [newReview, setNewReview] = useState({
        rating: 5,
        comment: "",
        image: null,
        file: null,
        fileName: null,
    });
    const photos = useMemo(() => newReview.file ? [newReview.file] : [], [newReview.file]);

    const handleReviewChange = (e) => {
        const {name, value} = e.target;
        setNewReview((prev) => ({...prev, [name]: value}));
    };
    const handleStarClick = (num) => {
        setNewReview((prev) => ({...prev, rating: num}));
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        if (submitting) return;
        setSubmitting(true);
        try {
            const ok = await onSubmit(newReview);
            if (ok) {
                setNewReview({ rating: 5,
                    comment: "",
                    image: null,
                    file: null,
                    fileName: null });
            }
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <form onSubmit={handleSubmit} className="ps-review-form" encType="multipart/form-data" >
            <h3>이야기 남기기</h3>
            <p className="ps-hint">배송 완료한 상품은 주문 상품별로 한 번 작성할 수 있습니다.</p>

            <div className="ps-rating" role="group" aria-label="상품 별점">
                {Array.from({length: 5}, (_, i) => (
                    <button type="button"
                        key={i}
                        aria-label={`${i + 1}점`}
                        aria-pressed={i < newReview.rating}
                        disabled={submitting}
                        onClick={() => handleStarClick(i + 1)}
                        className="ps-rating-star"
                    ><PiStarFill /></button>
                ))}
            </div>

            <label htmlFor={commentId}>리뷰 내용</label>
            <textarea
                id={commentId}
                name="comment"
                placeholder="리뷰를 입력하세요"
                value={newReview.comment}
                onChange={handleReviewChange}
                disabled={submitting}
                rows={3}
                maxLength={1000}
                required
            />

            <div className="ps-review-submit">
                <div className="w-full"><PhotoPicker files={photos}
                    onChange={files => setNewReview(previous => ({...previous, file: files[0] || null, fileName: files[0]?.name || null}))}
                    maxCount={1} disabled={submitting} label="리뷰 사진"/></div>

                <button
                    type="submit"
                    disabled={submitting}
                    className="ps-button"
                >
                    {submitting ? '등록 중...' : '등록하기'}
                </button>
            </div>
        </form>
    );
}
