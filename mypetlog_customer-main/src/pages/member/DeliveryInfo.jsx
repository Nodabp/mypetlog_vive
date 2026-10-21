import { DeliveryInfoCard } from "../../components/member/DeliveryInfoCard.jsx";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { useEffect, useState } from "react";
import { deleteAddress, getUserAddress, setDefaultAddress } from "../../api/myPageApi/UserAddressApi.js";
import { Link } from "react-router-dom";
import { toast } from "react-toastify";

export default function DeliveryInfo() {
    const user = useUserStore().user;
    const userId = user?.id;

    const [address, setAddress] = useState([]);

    const fetchAddresses = async () => {
        if (!userId) return;
        try {
            const res = await getUserAddress(userId);

            // 기본 배송지를 맨 위로
            const sorted = [...res].sort((a, b) => b.isDefault - a.isDefault);
            setAddress(sorted);
        } catch (err) {
            console.error("주소 불러오기 실패:", err);
        }
    };

    useEffect(() => {
        fetchAddresses();
    }, [userId]);

    // 삭제 처리
    const handleDelete = async (addressId) => {
        try {
            await deleteAddress(userId, addressId);
            toast.success("배송지가 삭제되었습니다.");
            setAddress((prev) => prev.filter((addr) => addr.id !== addressId));
        } catch (err) {
            console.error("주소 삭제 실패:", err);
            toast.error("삭제 중 오류가 발생했습니다.");
        }
    };

    // 기본 배송지 설정
    const handleSetDefault = async (addressId) => {
        try {
            await setDefaultAddress(userId, addressId);
            toast.success("기본 배송지가 변경되었습니다.");
            fetchAddresses();
        } catch (err) {
            console.error("기본 배송지 설정 실패:", err);
            toast.error("기본 배송지 설정에 실패했습니다.");
        }
    };

    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-50 mb-10 pt-10">
            <h1 className="text-4xl font-extrabold text-center mb-8">배송지 정보</h1>

            <Link to="/mypage/adddelivery">
                <div className="flex justify-end px-4 sm:px-0 mb-4">
                    <button className="bg-indigo-400 text-white px-4 py-2 rounded-md hover:bg-indigo-500 cursor-pointer">
                        배송지 추가
                    </button>
                </div>
            </Link>

            {address.length > 0 ? (
                address.map((addr) => (
                    <DeliveryInfoCard
                        key={addr.id}
                        address={addr}
                        userId={userId}
                        onDelete={handleDelete}
                        onSetDefault={handleSetDefault}
                    />
                ))
            ) : (
                <div className="text-center text-gray-500">배송지 정보가 없습니다...</div>
            )}
        </div>
    );
}
