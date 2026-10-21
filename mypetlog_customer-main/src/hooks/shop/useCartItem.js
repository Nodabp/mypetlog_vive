import {useEffect, useState} from "react";
import {getCartItems, modifyToCart, removeAllFromCart, removeOneFromCart} from "../../api/shopApi/shopCartItemApi";
import {toast} from "react-toastify";

export function useCartItems(userId) {
    const [items, setItems] = useState([]);
    const [loading, setLoading] = useState(false);
    const [reloadTrigger, setReloadTrigger] = useState(0);

    useEffect(() => {
        if (!userId) return;

        setLoading(true);
        getCartItems(userId)
            .then((res) => {
                if (res.success) {
                    const mappedItems = res.data.map((item) => ({
                        id: item.id,
                        productId: item.productId,
                        optionId: item.optionId,
                        name: item.productName,
                        option: item.optionName || "기본",
                        price: (item.price.amount)/item.quantity,
                        finalPrice: item.finalPrice.amount/item.quantity,
                        quantity: item.quantity,
                        image: item.imageUrl || "/placeholder.png",
                        discountAmount: item.discountAmount,
                        discountRate: item.discountRate,
                        discountType: item.discountType,
                        discountSource: item.discountSource,
                    }));
                    setItems(mappedItems);
                }
            })
            .catch((err) => {
                console.error("장바구니 조회 실패:", err);
                toast.error("장바구니를 불러오는 중 오류 발생");
            })
            .finally(() => setLoading(false));
    }, [userId, reloadTrigger]);

    const updateQuantity = async (id, delta) => {
        const item = items.find((i) => i.id === id);
        const newQty = Math.max(1, item.quantity + delta);

        const payload = {
            userId,
            productId: item.productId,
            optionId: item.optionId,
            quantity: newQty,
        };

        try {
            const res = await modifyToCart(payload);
            if (res.success) {
                setItems((prev) =>
                    prev.map((i) => (i.id === id ? { ...i, quantity: newQty } : i))
                );
                toast.success("수량이 수정되었습니다");
            } else {
                toast.error("수량 수정 실패");
            }
        } catch (err) {
            console.error("수량 수정 오류:", err);
            toast.error("서버 오류 발생");
        }
    };



    const deleteCartItem = async (id) => {
        try {
            const res = await removeOneFromCart(id);
            if (res.data.success) toast.success("장바구니 단건 삭제에 성공 하였습니다");
            setReloadTrigger((prev) => prev + 1);
        } catch (err) {
            console.log(err);
            toast.error("장바구니 단건 삭제에 실패 하였습니다.");
        }
    };

    const deleteAllCart = async () => {
        try {
            await removeAllFromCart(userId);
            toast("장바구니 비우기에 성공 하였습니다.");
            setReloadTrigger((prev) => prev + 1);
        } catch (err) {
            console.log(err);
            toast.error("장바구니 비우기에 실패 하였습니다.");
        }
    };

    const total = items.reduce((sum, item) => sum + item.finalPrice * item.quantity, 0);
    // const total = items.finalPrice
    return {
        items,
        loading,
        total,
        updateQuantity,
        deleteCartItem,
        deleteAllCart,
    };
}