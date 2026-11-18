import {useMemo, useState} from "react";
import PhotoPicker from "../common/PhotoPicker.jsx";
import {PiStarFill} from "react-icons/pi";

export default function ReviewForm({onSubmit}) {
    const [submitting, setSubmitting] = useState(false);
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
        <form onSubmit={handleSubmit} className="mt-10 border border-gray-300 p-4 rounded shadow-md" encType="multipart/form-data" >
            <h2 className="font-bold text-lg mb-4">리뷰 작성하기</h2>
            <p className="text-sm text-gray-500 mb-3">배송 완료한 상품은 주문 상품별로 한 번 작성할 수 있습니다.</p>

            <div className="flex items-center mb-3">
                {Array.from({length: 5}, (_, i) => (
                    <button type="button"
                        key={i}
                        aria-label={`${i + 1}점`}
                        aria-pressed={i < newReview.rating}
                        onClick={() => handleStarClick(i + 1)}
                        className={`cursor-pointer ${i < newReview.rating ? "text-yellow-500" : "text-gray-300"}`}
                    ><PiStarFill /></button>
                ))}
            </div>

            <textarea
                name="comment"
                placeholder="리뷰를 입력하세요"
                value={newReview.comment}
                onChange={handleReviewChange}
                className="border border-gray-400 rounded p-2 w-full mb-3"
                rows={3}
                maxLength={1000}
                required
            />

            <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center mb-3 gap-4">
                <div className="w-full"><PhotoPicker files={photos}
                    onChange={files => setNewReview(previous => ({...previous, file: files[0] || null, fileName: files[0]?.name || null}))}
                    maxCount={1} disabled={submitting} label="리뷰 사진"/></div>

                <button
                    type="submit"
                    disabled={submitting}
                    className="bg-indigo-500 text-white px-6 py-2 rounded hover:bg-indigo-600 mt-2 sm:mt-0 sm:ml-auto flex-shrink-0 w-full sm:w-auto text-center"
                >
                    {submitting ? '등록 중...' : '등록하기'}
                </button>
            </div>
        </form>
    );
}
