import { useState } from "react";
import ConfirmModal from "../common/ConfirmModal.jsx";

export function DeliveryInfoCard({ address, busy, onDelete, onSetDefault }) {
    const [isModalOpen, setIsModalOpen] = useState(false);

    if (!address) return null;

    return (
        <>
            <section aria-label={`배송지 ${address.receiverName}`} className={`${address.isDefault ? "bg-[var(--pg-soft)]" : "bg-white"} rounded-2xl shadow-none mt-10 max-w-3xl mx-auto p-8 hover:shadow-xl transition`}>
                <div className="divide-y divide-gray-300">
                    <div className="flex justify-between items-center py-4">
                        <div className="w-32 font-semibold text-gray-600 text-lg">주문자</div>
                        <div className="text-gray-800">{address.receiverName}</div>
                    </div>

                    <div className="flex justify-between items-center py-4">
                        <div className="w-32 font-semibold text-gray-600 text-lg">배송지</div>
                        <div className="text-gray-800 text-right">
                            {address.state} {address.city} {address.street}
                        </div>
                    </div>

                    <div className="flex justify-between items-center py-4">
                        <div className="w-32 font-semibold text-gray-600 text-lg">우편번호</div>
                        <div className="text-gray-800">{address.zipCode}</div>
                    </div>

                    <div className="flex justify-between items-center py-4">
                        <div className="w-32 font-semibold text-gray-600 text-lg">요청사항</div>
                        <div className="text-gray-800 text-right">{address.deliveryMemo}</div>
                    </div>

                    <div className="flex justify-between py-4"><span>휴대폰 번호</span><span>{address.receiverPhone}</span></div>
                    {/* 버튼 영역 */}
                    <div className="flex justify-end gap-4 pt-4">
                        <button
                            onClick={() => !address.isDefault && onSetDefault(address.id)}
                            disabled={busy || address.isDefault}
                            className={`px-2 py-1 rounded-xl transition cursor-pointer
                                ${address.isDefault
                                ? "bg-gray-300 text-gray-500 cursor-not-allowed"
                                : "bg-[var(--pg-primary)] text-white hover:bg-[var(--pg-primary)]"}`}
                        >
                            {address.isDefault ? '기본 배송지' : '기본 배송지로 설정'}
                        </button>

                        <button
                            onClick={() => !address.isDefault && setIsModalOpen(true)}
                            disabled={busy || address.isDefault}
                            className={`px-4 py-2 rounded-xl transition cursor-pointer 
                                ${address.isDefault
                                ? "bg-gray-300 text-gray-500 cursor-not-allowed"
                                : "bg-red-500 text-white hover:bg-red-600"}`}
                        >
                            삭제
                        </button>
                    </div>
                </div>
            </section>

            <ConfirmModal
                isOpen={isModalOpen}
                onClose={() => setIsModalOpen(false)}
                title="배송지 삭제"
                message="정말 이 배송지를 삭제하시겠습니까?"
                onConfirm={() => {
                    onDelete && onDelete(address.id);
                    setIsModalOpen(false);
                }}
                confirmText="삭제"
                cancelText="취소"
            />
        </>
    );
}
