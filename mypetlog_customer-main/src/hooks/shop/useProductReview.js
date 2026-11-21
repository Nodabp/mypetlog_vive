import { useState, useEffect, useRef, useCallback } from "react";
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
    const [status, setStatus] = useState('loading');
    const [page, setPage] = useState(1);
    const [totalPages, setTotalPages] = useState(0);
    const [submitting, setSubmitting] = useState(false);
    const submitLock = useRef(false);
    const requestVersion = useRef(0);
    const pendingPhoto = useRef(null);

    const fetchReviews = useCallback(async () => {
        const version = ++requestVersion.current;
        setStatus('loading');
        try {
            const r = await getProductReviewSearch({
                page,
                size: 10,
                sortBy: "createdAt",
                asc: false,
                productId: productId,
                keyword: "",
            })
            if (r?.success !== true || !Array.isArray(r.data?.content) || !Number.isSafeInteger(r.data.totalPages) || r.data.totalPages < 0) throw new Error('Invalid review response');
            if (version !== requestVersion.current) return;
            if (page > Math.max(1, r.data.totalPages)) { setPage(Math.max(1, r.data.totalPages)); return; }
            setReviews(normalizeReviews(r.data));
            setTotalPages(r.data.totalPages);
            setStatus('ready');
        } catch {
            if (version === requestVersion.current) setStatus('error');
        }
    }, [productId, page]);

    useEffect(() => {
        /* 리뷰 로딩 */
        if (productId) fetchReviews();
        return () => { requestVersion.current++; };
    }, [productId, fetchReviews]);

    const submitReview = async (newReview) => {
        /* 리뷰 작성 */


        if (!userId) {
            /* 아이디가 없으면 리턴 */
            toast.error("로그인이 필요합니다.");
            return false;
        }

        if (!newReview.comment.trim()) return false;
        if (submitLock.current) return false;
        submitLock.current = true;
        setSubmitting(true);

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
        } finally {
            submitLock.current = false;
            setSubmitting(false);
        }
    };

    const changePage = next => {
        if (submitLock.current || !Number.isSafeInteger(next) || next < 1 || next > totalPages || next === page) return;
        requestVersion.current++;
        setStatus('loading');
        setPage(next);
    };
    return { reviews, status, retry: fetchReviews, submitReview, page, totalPages, changePage, submitting };
}
