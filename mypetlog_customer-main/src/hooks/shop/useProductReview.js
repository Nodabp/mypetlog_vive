import { useState, useEffect } from "react";
import {
    createReview,
    getProductReviewSearch,
    postReviewFile
} from "../../api/shopApi/shopReviewApi.js";
import { normalizeReviews, shopUtil } from "../../util/shopUtil.js";
import { toast } from "react-toastify";

export function useProductReview(productId, userId) {
    const [reviews, setReviews] = useState([]);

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

            const createdRes = await createReview(payload);

            const createOk = shopUtil(createdRes, ["success", "data.success"], true);

            if (!createOk) {
                const msg = shopUtil(createdRes, ["message", "data.message"], "리뷰 작성에 실패했습니다.");
                alert(msg);
                return false;
            }

            const created = shopUtil(createdRes, ["data", "data.data"], null);
            const createdReviewId = created?.reviewId;
            console.log("createdReviewId:", createdReviewId);

            if (newReview.file && createdReviewId) {
                const formData = new FormData();
                formData.append("file", newReview.file);
                await postReviewFile(createdReviewId, newReview.file);
            }

            await fetchReviews();
            return true;
        } catch (err) {
            console.error("리뷰 등록 실패:", err);
            alert("리뷰 등록 중 오류가 발생했습니다.");
            return false;
        }
    };

    return { reviews, submitReview };
}