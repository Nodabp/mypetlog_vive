import {Link, useNavigate, useParams} from "react-router-dom";
import {RiShoppingBagLine} from "react-icons/ri";
import {useEffect, useState} from "react";
import {useProduct} from "../../hooks/shop/useProduct.js";
import ReviewList from "../../components/shop/ReviewList.jsx";
import ReviewForm from "../../components/shop/ReviewForm.jsx";
import QuantityInput from "../../components/shop/QuntitiyInput.jsx";
import {useProductReview} from "../../hooks/shop/useProductReview.js";
import {addToCart} from "../../api/shopApi/shopCartItemApi.js";
import {toast} from "react-toastify";
import {useUserStore} from "../../hooks/store/useUserStore.js";
import {getWholeWonPercentageDiscount} from './paymentOptions.js';

export default function Product() {
    const user = useUserStore((state) => state.user);
    const userId = user?.id;

    const {id} = useParams();
    const productId = Number(id);

    const [quantity, setQuantity] = useState(1);
    const [selectOptionId, setSelectOptionId] = useState(null);

    const {product} = useProduct(productId, userId);
    const {reviews, submitReview} = useProductReview(productId, userId);

    const selectedOption = product?.options?.find((opt) => opt.id === selectOptionId);

    const basePrice = product?.price || 0;
    const optionPrice = selectedOption?.priceDiff || 0;
    const combinedPrice = basePrice + optionPrice;

    let finalPrice = combinedPrice;

    const navigate = useNavigate();

    if (product.discountType === "PERCENT" && product.discountRate) {
        finalPrice = combinedPrice - getWholeWonPercentageDiscount(combinedPrice, product.discountRate);
    } else if (product.discountType === "FIXED" && product.discountAmount) {
        finalPrice = combinedPrice - Math.min(combinedPrice, Math.max(0, product.discountAmount));
    }

    useEffect(() => {
        if (product?.options?.length > 0 && selectOptionId === null) {
            setSelectOptionId(product.options[0].id);
        }
    }, [product]);

    const handleAddToCart = async () => {
        if (!userId) {
            toast("로그인된 사용자만 사용할 수 있습니다");
            return;
        }

        const toCartData = {
            userId,
            productId,
            quantity,
            optionId: selectOptionId,
        };

        try {
            const addData = await addToCart(toCartData);
            if (addData.success) {
                toast.success("장바구니 추가 성공!");
            } else {
                toast.error("장바구니 추가 실패");
            }
        } catch (error) {
            console.error("장바구니 추가 오류:", error.message);
            toast.error("서버 오류가 발생했습니다");
        }
    };

    const handleToPayment = async () => {
        if (!userId) {
            toast("로그인 된 사용자만 사용이 가능합니다.")
            return;
        }

        const toCartData = {
            userId,
            productId,
            quantity,
            optionId: selectOptionId,
        };

        try {
            const addData = await addToCart(toCartData);
            if (addData.success) {
                navigate("/shop/cart")
            } else {
                toast.error("장바구니 이동에 실패 하였습니다. ");
            }
        } catch (error) {
            console.error("장바구니 추가 오류:", error.message);
            toast.error("서버 오류가 발생했습니다");
        }

    };

    if (!product) {
        return <div className="text-center py-10">로딩 중...</div>;
    }

    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-20 mb-10 pt-4">
            <Link to="/shop">
                <h1 className="font-extrabold text-2xl flex items-center gap-2 hover:text-gray-700">
                    <RiShoppingBagLine/>
                    SHOP
                </h1>
            </Link>

            {/* 상품 상세 */}
            <div className="pt-8">
                <div className="text-center mb-8">
                    <span className="border-b text-3xl font-bold">{product.name || "상품"}</span>
                </div>

                <div className="flex flex-col md:flex-row w-full gap-8 justify-center items-start">
                    {/* 이미지 */}
                    <div
                        className="w-full max-w-[450px] aspect-square bg-gray-100 rounded-md overflow-hidden shadow mx-auto flex-shrink-0">
                        <img
                            src={product.imageUrls?.[0] || product.thumbnailUrl || "/placeholder.png"}
                            alt={product.name}
                            className="w-full h-full object-cover"
                        />
                    </div>

                    {/* 정보 */}
                    <div className="flex-1 flex flex-col gap-5 w-full">
                        {product.categoryName && (
                            <span className="bg-indigo-500 text-gray-100 rounded px-2 py-1 text-xs w-20 text-center">
                {product.categoryName}
              </span>
                        )}

                        <h2 className="text-2xl sm:text-3xl font-bold border-b pb-2 text-center md:text-left">
                            {product.name}
                        </h2>

                        <p className="text-gray-700 text-center md:text-left">
                            {product.description || "상품 설명이 없습니다."}
                        </p>

                        {/* 옵션 */}
                        {product.options?.length > 0 && (
                            <div className="mb-3">
                                <div className="mb-1 font-semibold">옵션</div>
                                <select
                                    className="border border-gray-500 rounded p-2 w-full"
                                    value={selectOptionId || ""}
                                    onChange={(e) => setSelectOptionId(Number(e.target.value))}
                                >
                                    <option value="" disabled>옵션을 선택하세요</option>
                                    {product.options.map((opt) => (
                                        <option key={opt.id} value={opt.id}>
                                            {opt.name} {opt.priceDiff > 0 ? `(+${opt.priceDiff.toLocaleString()}원)` : ""}
                                        </option>
                                    ))}
                                </select>
                            </div>
                        )}

                        {/* 수량 */}
                        <QuantityInput quantity={quantity} setQuantity={setQuantity}/>


                        {/* 가격/버튼 */}
                        <hr className="my-2"/>
                        <div className="flex flex-col sm:flex-row sm:items-center gap-3 justify-between">
                            {/*<div className="font-extrabold text-2xl text-indigo-700">*/}
                            {/*    {finalPrice.toLocaleString()}원*/}
                            {/*</div>*/}
                            <div className="flex items-center gap-2">
                                {product.discountSource &&
                                    <span className="line-through text-gray-400 text-lg">
                                    {combinedPrice.toLocaleString()}원
                                </span>
                                }
                                <span className="text-indigo-700 font-bold text-2xl">
                                    {(finalPrice * quantity).toLocaleString()}원
                                </span>

                            </div>
                            <div className="flex gap-3 flex-wrap">
                                <button
                                    className="bg-indigo-400 px-4 py-2 text-white rounded hover:bg-indigo-500 shadow-sm cursor-pointer"
                                    onClick={handleAddToCart}
                                >
                                    장바구니 추가
                                </button>
                                <button
                                    onClick={handleToPayment}
                                    className="border border-gray-400 px-4 py-2 rounded hover:bg-gray-200 shadow-sm cursor-pointer"
                                >
                                    구매하기
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <hr className="mt-20 text-gray-400"/>

            {/* 리뷰 섹션 */}
            <div className="pt-10">
                <div className="font-extrabold text-2xl flex items-center gap-2 justify-center mb-6">
                    상품 리뷰
                </div>

                <ReviewList reviews={reviews}/>
                <ReviewForm onSubmit={submitReview}/>
            </div>
        </div>
    );
}
