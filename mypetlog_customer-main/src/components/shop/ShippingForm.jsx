import React from "react";
import AddressSearch from "../common/AddressSearch.jsx";

export default function ShippingForm({ form, setForm, addressList = [] }) {
    const handleChange = (e) => {
        const { name, value } = e.target;
        if (name in form.shippingAddress) {
            setForm((prev) => ({
                ...prev,
                shippingAddress: {
                    ...prev.shippingAddress,
                    [name]: value,
                },
            }));
        } else {
            setForm((prev) => ({ ...prev, [name]: value }));
        }
    };

    const handleAddressComplete = ({ fullAddress, zipCode }) => {
        const parts = fullAddress.split(" ");
        const state = parts[0] || "";
        const city = parts[1] || "";
        const street = parts.slice(2).join(" ");

        setForm((prev) => ({
            ...prev,
            shippingAddress: {
                ...prev.shippingAddress,
                zipCode,
                state,
                city,
                street,
            },
        }));
    };

    const handleSelectAddress = (id) => {
        const selected = addressList.find((addr) => addr.id === Number(id));
        if (selected) {
            setForm({
                receiverName: selected.receiverName,
                receiverPhone: selected.receiverPhone,
                shippingAddress: {
                    country: selected.country,
                    state: selected.state,
                    city: selected.city,
                    street: selected.street,
                    zipCode: selected.zipCode,
                },
                deliveryMemo: selected.deliveryMemo || "",
                currency: "KRW",
            });
        }
    };

    return (
        <section className="mb-10">
            <h2 className="text-xl font-bold text-gray-700 mb-4 pl-2">배송 정보</h2>

            {/* 드롭다운 (주소 리스트가 있을 경우만 표시) */}
            {addressList.length > 0 && (
                <div className="mb-4">
                    <select aria-label="저장된 배송지 선택"
                        onChange={(e) => handleSelectAddress(e.target.value)}
                        className="w-full border border-gray-300 rounded px-3 py-2"
                        defaultValue=""
                    >
                        <option value="" disabled>배송지 선택</option>
                        {addressList.map((addr) => (
                            <option key={addr.id} value={addr.id}>
                                [{addr.receiverName}] {addr.state} {addr.city} {addr.street}
                            </option>
                        ))}
                    </select>
                </div>
            )}

            <div className="space-y-4">
                <input aria-label="수령인 이름"
                    type="text"
                    name="receiverName"
                    value={form.receiverName}
                    onChange={handleChange}
                    className="w-full border border-gray-300 rounded px-3 py-2"
                    placeholder="수령인 이름"
                />
                <input aria-label="휴대폰 번호"
                    type="text"
                    name="receiverPhone"
                    value={form.receiverPhone}
                    onChange={handleChange}
                    className="w-full border border-gray-300 rounded px-3 py-2"
                    placeholder="연락처"
                />
                <div className="flex gap-2">
                    <input aria-label="우편번호"
                        type="text"
                        name="zipCode"
                        value={form.shippingAddress.zipCode}
                        readOnly
                        className="w-32 border border-gray-300 rounded px-3 py-2"
                        placeholder="우편번호"
                    />
                    <AddressSearch onComplete={handleAddressComplete} />
                </div>
                <input aria-label="시·도"
                    type="text"
                    name="state"
                    value={form.shippingAddress.state}
                    readOnly
                    className="w-full border border-gray-300 rounded px-3 py-2"
                    placeholder="시/도"
                />
                <input aria-label="시·군·구"
                    type="text"
                    name="city"
                    value={form.shippingAddress.city}
                    readOnly
                    className="w-full border border-gray-300 rounded px-3 py-2"
                    placeholder="시/군/구"
                />
                <input aria-label="상세 주소"
                    type="text"
                    name="street"
                    value={form.shippingAddress.street}
                    onChange={handleChange}
                    className="w-full border border-gray-300 rounded px-3 py-2"
                    placeholder="상세 주소"
                />
                <textarea aria-label="배송 메모"
                    name="deliveryMemo"
                    value={form.deliveryMemo}
                    onChange={handleChange}
                    className="w-full border border-gray-300 rounded px-3 py-2"
                    placeholder="배송 메모"
                />
            </div>
        </section>
    );
}
