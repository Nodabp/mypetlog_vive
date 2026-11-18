import { useState, useEffect, useRef } from "react";
import {
    createReview,
    getProductReviewSearch,
    postReviewFile,
    updateReview
} from "../../api/shopApi/shopReviewApi.js";
import { normalizeReviews } from "../../util/shopUtil.js";
import { toast } from "react-toastify";

export function useProductReview(productId, userId) {
    const [reviews, setReviews] = useState([]);
    const pendingPhoto = useRef(null);

    const fetchReviews = async () => {
        try {
            const r = await getProductReviewSearch({
                page: 1,
                size: 10,
                sortBy: "createdAt",
                asc: false,
                productId: productId,
                keyword: "",
            })
            setReviews(normalizeReviews(r.data));
        } catch (e) {
            console.error("리뷰 불러오기 실패:", e);
        }
    };

    useEffect(() => {
        /* 리뷰 로딩 */
        if (productId) fetchReviews();

    }, [productId]);

    const submitReview = async (newReview) => {
        /* 리뷰 작성 */


        if (!userId) {
            /* 아이디가 없으면 리턴 */
            toast.error("로그인이 필요합니다.");
            return false;
        }

        if (!newReview.comment.trim()) return false;

        try {
            const payload = {
                userId,
                orderProductId : productId,
                rating: newReview.rating,
                content: newReview.comment,
                imageUrl: null,
            };

            const pending = pendingPhoto.current;
            const retry = pending?.productId === productId && pending?.userId === userId;
            const createdRes = retry
                ? await updateReview(pending.reviewId, userId, {rating: newReview.rating, content: newReview.comment})
                : await createReview(payload);
            const createdReviewId = createdRes.data.reviewId;
            pendingPhoto.current = {productId, userId, reviewId: createdReviewId};

            if (newReview.file && createdReviewId) {
                try {
                    await postReviewFile(createdReviewId, newReview.file);
                } catch {
                    toast.warn('리뷰는 저장됐지만 사진 등록에 실패했습니다. 선택한 사진을 유지했으니 다시 등록해 주세요.');
                    await fetchReviews();
                    return false;
                }
            }

            await fetchReviews();
            pendingPhoto.current = null;
            return true;
        } catch (err) {
            console.error("리뷰 등록 실패:", err);
            toast.error(err.response?.data?.message || err.message || '리뷰 등록 중 오류가 발생했습니다.');
            return false;
        }
    };

    return { reviews, submitReview };
}
