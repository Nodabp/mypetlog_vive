import React from "react";

export default function CartItem({item, onDelete, onUpdate}) {
    return (
        <div className="flex flex-col sm:flex-row gap-4 border-b-2 border-gray-300 pb-6 mb-4 relative">
            {/* 이미지 */}
            <div className="flex-shrink-0 w-full sm:w-auto">
                <img
                    src={item.image}
                    alt={item.name}
                    className="w-full h-64 sm:w-40 sm:h-40 md:w-48 md:h-48 rounded object-cover"
                />
            </div>

            {/* 삭제 버튼 */}
            <div className="absolute top-0 right-0 z-10">
                <button
                    onClick={() => onDelete(item.id)}
                    className="px-3 py-1 bg-indigo-400 text-white rounded hover:bg-indigo-500 text-sm cursor-pointer"
                >
                    삭제
                </button>
            </div>

            {/* 정보 */}
            <div className="flex-1 flex flex-col justify-between pt-4 sm:pt-0">
                <h2 className="font-bold text-lg sm:text-xl md:text-2xl">{item.name}</h2>
                <p className="font-medium text-gray-500 text-sm sm:text-base md:text-lg">{item.option}</p>

                {/* 수량 조절 */}
                <div className="flex items-center mt-2 gap-2 justify-between">
                    <div className="flex items-center gap-2">
                        <button
                            onClick={() => onUpdate(item.id, -1)}
                            className="w-8 h-8 sm:w-9 sm:h-9 flex items-center justify-center bg-indigo-100 text-indigo-700 font-bold rounded hover:bg-indigo-200 transition"
                        >
                            -
                        </button>
                        <input
                            type="number"
                            value={item.quantity}
                            onChange={(e) => {
                                const val = Math.max(1, parseInt(e.target.value) || 1);
                                onUpdate(item.id, val - item.quantity); // delta 계산
                            }}
                            className="w-12 sm:w-16 text-center border rounded px-2 py-1 text-sm sm:text-base"
                        />
                        <button
                            onClick={() => onUpdate(item.id, 1)}
                            className="w-8 h-8 sm:w-9 sm:h-9 flex items-center justify-center bg-indigo-500 text-white font-bold rounded hover:bg-indigo-600 transition"
                        >
                            +
                        </button>
                    </div>
                </div>

                {/* 가격 */}
                <div className="text-right text-lg sm:text-xl md:text-2xl font-bold text-indigo-600">
                    {item.discountAmount > 0 ? (
                        <div className="flex flex-col items-end">
              <span className="line-through text-gray-400 text-base">
                {(item.price * item.quantity).toLocaleString()}원
              </span>
                            <span>{(item.finalPrice * item.quantity).toLocaleString()}원</span>
                            <span className="text-sm text-red-500 font-medium">
                {item.discountType === "PERCENT"
                    ? `${item.discountRate}% ${item.discountSource === "PRODUCT" ? "상품 할인" : "카테고리 할인"}`
                    : `-${(item.discountAmount * item.quantity).toLocaleString()}원 할인`}
                         </span>
                        </div>
                    ) : (
                        <span>{(item.price * item.quantity).toLocaleString()}원</span>
                    )}
                </div>
            </div>
        </div>
    );
}