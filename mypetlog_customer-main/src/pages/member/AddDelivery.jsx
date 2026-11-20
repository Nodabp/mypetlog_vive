import { useState } from "react";
import AddressSearch from "../../components/common/AddressSearch.jsx";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { toast } from "react-toastify";
import { addAddress } from "../../api/myPageApi/UserAddressApi.js";
import { Navigate, useNavigate } from "react-router-dom";

export default function AddDelivery() {
    const user = useUserStore().user;
    const navigate = useNavigate();
    const [submitting,setSubmitting]=useState(false);
    const [isDefault,setIsDefault]=useState(false);

    const [form, setForm] = useState({
        receiverName: "",
        receiverPhone: "",
        state: "",
        city: "",
        street: "",
        detailAddress: "",
        zipCode: "",
        deliveryMemo: "",
    });

    const handleChange = (e) => {
        const { name, value } = e.target;
        setForm(prev => ({ ...prev, [name]: value }));
    };

    const handleAddressComplete = ({ fullAddress, zipCode }) => {
        // 예: fullAddress = "서울특별시 강남구 테헤란로 123"
        const [state, city, ...rest] = fullAddress.split(" ");
        const street = rest.join(" ");
        setForm(prev => ({
            ...prev,
            state,
            city,
            street,
            zipCode,
        }));
    };

    const handleSubmit = async () => {
        if (submitting) return;
        if (!user?.id) {
            toast.error("로그인 후 등록할 수 있습니다.");
            return;
        }

        if (!form.receiverName.trim() || form.receiverName.trim().length>120 ||
            !/^01[016789]-\d{3,4}-\d{4}$/.test(form.receiverPhone) ||
            !form.state.trim() || !form.city.trim() || !form.street.trim() ||
            !/^\d{5}$/.test(form.zipCode) || form.deliveryMemo.length>100 ||
            (form.street+(form.detailAddress?', '+form.detailAddress:'')).length>200) {
            toast.error('수령인·휴대폰 번호·주소·우편번호를 확인해주세요. 요청사항은 100자 이내입니다.');return;
        }
        const payload = {
            city: form.city,
            state: form.state,
            street: form.detailAddress
                ? `${form.street}, ${form.detailAddress}`
                : form.street,
            zipCode: form.zipCode,
            country: "대한민국",
            receiverName: form.receiverName.trim(),
            receiverPhone: form.receiverPhone,
            deliveryMemo: form.deliveryMemo,
            isDefault,
        };

        try {
            setSubmitting(true);
            await addAddress(user.id, payload);
            toast.success("배송지가 등록되었습니다!");
            setForm({
                receiverName: "",
                receiverPhone: "",
                state: "",
                city: "",
                street: "",
                detailAddress: "",
                zipCode: "",
                deliveryMemo: "",
            });
            navigate(`/mypage/deliveryinfo/${user.id}`);
        } catch {
            toast.error("배송지 등록 중 오류가 발생했습니다.");
        } finally {
            setSubmitting(false);
        }
    };

    if (!user) return <Navigate to="/login" replace/>;
    return (
        <div className="pg-page">
            <h1 className="text-4xl font-extrabold text-center mb-10">배송지 추가</h1>

            <div className="bg-white rounded-2xl shadow-none max-w-3xl mx-auto p-6 sm:p-8 hover:shadow-xl transition">
                <div className="divide-y divide-gray-300">

                    {/* 주문자 */}
                    <div className="flex flex-col md:flex-row justify-between items-start md:items-center py-4">
                        <label className="w-full md:w-32 font-semibold text-gray-600 text-lg mb-2 md:mb-0">주문자</label>
                        <input aria-label="수령인 이름"
                            type="text"
                            name="receiverName"
                            value={form.receiverName}
                            onChange={handleChange}
                            placeholder="주문자 이름 입력"
                            className="w-full md:w-2/3 p-3 border-2 border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-[var(--pg-primary)] bg-white"
                        />
                    </div>

                    {/* 휴대폰 */}
                    <div className="flex flex-col md:flex-row justify-between items-start md:items-center py-4">
                        <label className="w-full md:w-32 font-semibold text-gray-600 text-lg mb-2 md:mb-0">휴대폰 번호</label>
                        <input aria-label="휴대폰 번호"
                            type="text"
                            name="receiverPhone"
                            value={form.receiverPhone}
                            onChange={handleChange}
                            placeholder="010-1234-5678"
                            className="w-full md:w-2/3 p-3 border-2 border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-[var(--pg-primary)] bg-white"
                        />
                    </div>

                    {/* 도로명 주소 */}
                    <div className="flex flex-col md:flex-row justify-between items-start md:items-center py-4 gap-2">
                        <label className="w-full md:w-32 font-semibold text-gray-600 text-lg mb-2 md:mb-0">도로명 주소</label>
                        <div className="flex flex-col sm:flex-row w-full md:w-2/3 gap-2">
                            <input aria-label="도로명 주소"
                                type="text"
                                value={`${form.state} ${form.city} ${form.street}`}
                                readOnly
                                className="flex-1 p-3 border-2 border-gray-300 rounded-xl bg-gray-100"
                            />
                            <AddressSearch onComplete={handleAddressComplete} />
                        </div>
                    </div>

                    {/* 상세주소 */}
                    <div className="flex flex-col md:flex-row justify-between items-start md:items-center py-4">
                        <label className="w-full md:w-32 font-semibold text-gray-600 text-lg mb-2 md:mb-0">상세주소</label>
                        <input aria-label="상세 주소"
                            type="text"
                            name="detailAddress"
                            value={form.detailAddress}
                            onChange={handleChange}
                            placeholder="상세주소 입력"
                            className="w-full md:w-2/3 p-3 border-2 border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-[var(--pg-primary)] bg-white"
                        />
                    </div>

                    {/* 우편번호 */}
                    <div className="flex flex-col md:flex-row justify-between items-start md:items-center py-4">
                        <label className="w-full md:w-32 font-semibold text-gray-600 text-lg mb-2 md:mb-0">우편번호</label>
                        <input aria-label="우편번호"
                            type="text"
                            name="zipCode"
                            value={form.zipCode}
                            onChange={handleChange}
                            placeholder="우편번호 입력"
                            className="w-full md:w-2/3 p-3 border-2 border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-[var(--pg-primary)] bg-white"
                        />
                    </div>

                    {/* 요청사항 */}
                    <div className="flex flex-col md:flex-row justify-between items-start py-4">
                        <label className="w-full md:w-32 font-semibold text-gray-600 text-lg mb-2 md:mb-0">요청사항</label>
                        <textarea aria-label="배송 메모"
                            name="deliveryMemo"
                            value={form.deliveryMemo}
                            onChange={handleChange}
                            placeholder="요청사항 입력"
                            rows={3}
                            className="w-full md:w-2/3 p-3 border-2 border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-[var(--pg-primary)] resize-none bg-white"
                        />
                    </div>
                </div>

                {/* 제출 버튼 */}
                <label className="flex gap-2 mt-4"><input type="checkbox" checked={isDefault} onChange={e=>setIsDefault(e.target.checked)} disabled={submitting}/>기본 배송지로 등록</label>
                <p>첫 배송지는 자동으로 기본 배송지로 등록됩니다.</p>
                <div className="flex justify-center mt-8">
                    <button
                        onClick={handleSubmit}
                        disabled={submitting}
                        className="w-full sm:w-auto px-10 py-3 bg-[var(--pg-primary)] text-white font-semibold rounded-xl shadow-none hover:bg-[var(--pg-primary)] transition-all cursor-pointer"
                    >
                        배송지 등록
                    </button>
                </div>
            </div>
        </div>

    );
}
