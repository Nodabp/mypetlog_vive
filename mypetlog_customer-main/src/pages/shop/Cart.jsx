import {ShoppingCart} from "lucide-react";
import {useUserStore} from "../../hooks/store/useUserStore";
import CartItem from "../../components/shop/CartItem.jsx";
import {useCartItems} from "../../hooks/shop/useCartItem.js";
import {useNavigate} from "react-router-dom";
import {toast} from "react-toastify";

export default function Cart() {
    const user = useUserStore((state) => state.user);
    const navigate = useNavigate();
    const {
        items,
        loading,
        total,
        updateQuantity,
        deleteCartItem,
        deleteAllCart,
    } = useCartItems(user?.id);

    const handleOnOrder = () => {
        if (!user) {return}
        if(items.length <= 0) return toast("장바구니에 아이템이 없습니다.")
        navigate("/shop/order");
    }

    if (loading) {
        return <div className="text-center py-10">로딩중...</div>;
    }

    return (
        <div className="container mx-auto px-4 sm:px-6 md:px-10 lg:px-20 mb-10 mt-6">
            <div className="container mx-auto px-6">
                <h1 className="text-3xl font-bold mb-8">
                    <div className="flex items-center gap-2">
                        <ShoppingCart />
                        <span className="text-2xl">장바구니</span>
                    </div>
                </h1>

                <div className="flex flex-col gap-6">
                    {items.map((item) => (
                        <CartItem
                            key={item.id}
                            item={item}
                            onDelete={deleteCartItem}
                            onUpdate={updateQuantity}
                        />
                    ))}
                </div>
                <div className="mt-4 flex flex-col sm:flex-row justify-between items-center gap-4">
                    <div className="text-lg sm:text-xl font-bold text-center sm:text-left w-full sm:w-auto">
                        총 금액: <span className="text-indigo-700">{total.toLocaleString()}원</span>
                    </div>
                    <div className="flex gap-3 flex-wrap">
                        <button
                            onClick={deleteAllCart}
                            className="border border-gray-400 px-4 py-2 rounded-xl hover:bg-gray-200 shadow-sm cursor-pointer"
                        >
                            전체 비우기
                        </button>
                        <button
                            className="bg-indigo-500 text-white px-6 py-3 rounded-xl shadow hover:bg-indigo-600 text-base sm:text-lg"
                            onClick={handleOnOrder}
                        >
                            구매하기
                        </button>
                    </div>
                </div>
            </div>
        </div>
    );
}