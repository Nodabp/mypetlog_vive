import { useEffect, useState } from "react";
import { toast } from "react-toastify";
import { useUserStore } from "../../hooks/store/useUserStore.js";
import { getUserAddress } from "../../api/myPageApi/UserAddressApi.js";
import AddressSearch from "../../components/common/AddressSearch.jsx";
import { updateUser } from "../../api/myPageApi/MyPageApi.js";
import { uploadProfileImage, deleteProfileImage } from "../../api/myPageApi/ProfileImageApi.js";

export default function ModifyMyInfo() {
    const user = useUserStore().user;

    const [preview, setPreview] = useState(null);
    const [tempDetail, setTempDetail] = useState(""); // 상세 주소 임시 저장용

    const [form, setForm] = useState({
        birthDate: "",
        email: "",
        nickname: "",
        phone: "",
        profileImage: null, // File 객체
        address: {
            country: "",
            state: "",
            city: "",
            street: "",
            zipCode: "",
            phone: "",
        },
    });

    // 유저 기본 정보 초기화
    useEffect(() => {
        if (!user) return;
        setForm(prev => ({
            ...prev,
            birthDate: user.birthDate || "",
            email: user.email || "",
            nickname: user.nickname || "",
        }));
    }, [user]);

    // 기본 주소 불러오기
    useEffect(() => {
        if (!user?.id) return;

        const fetchAddress = async () => {
            try {
                const infoArray = await getUserAddress(user.id);
                const defaultAddr = infoArray.find(addr => addr.isDefault);

                if (defaultAddr) {
                    const [road, detail] = defaultAddr.street.split(",");

                    setTempDetail(detail?.trim() || ""); // 상세 주소만 임시 저장

                    setForm(prev => ({
                        ...prev,
                        address: {
                            country: defaultAddr.country || "대한민국",
                            state: defaultAddr.state || "",
                            city: defaultAddr.city || "",
                            street: road.trim() || "",
                            zipCode: defaultAddr.zipCode || "",
                            phone: defaultAddr.receiverPhone || "",
                        },
                    }));
                }
            } catch (error) {
                console.error("주소 불러오기 실패:", error);
                toast.error("주소 정보를 불러오지 못했습니다.");
            }
        };

        fetchAddress();
    }, [user]);

    // 입력값 변경 처리
    const handleChange = (e) => {
        const { name, value, files } = e.target;

        if (name === "phone" || name === "address.phone") {
            const phoneRegex = /^[0-9-]*$/;
            if (!phoneRegex.test(value)) return;
        }

        if (name === "profileImage") {
            const file = files?.[0];
            if (!file) return;
            setForm(prev => ({ ...prev, profileImage: file }));
            setPreview(URL.createObjectURL(file));
            return;
        }

        if (name.startsWith("address.")) {
            const key = name.split(".")[1];
            setForm(prev => ({
                ...prev,
                address: { ...prev.address, [key]: value },
            }));
        } else if (name === "detail") {
            setTempDetail(value); // 상세 주소는 임시 state에 저장
        } else {
            setForm(prev => ({ ...prev, [name]: value }));
        }
    };

    // 폼 제출
    const handleSubmit = async (e) => {
        e.preventDefault();

        // street + 상세주소 합치기
        const combinedStreet = tempDetail
            ? `${form.address.street}, ${tempDetail}`
            : form.address.street;

        const updatedForm = {
            ...form,
            address: {
                ...form.address,
                street: combinedStreet,
            },
        };

        // 프로필 이미지 처리
        let profileImageUrl = user.profileImageUrl; // 기존 이미지
        try {
            if (form.profileImage instanceof File) {
                if (user.profileImageUrl) {
                    await deleteProfileImage(user.id); // 기존 이미지 삭제
                }
                const uploadRes = await uploadProfileImage(user.id, form.profileImage); // 새 이미지 업로드
                profileImageUrl = uploadRes.url; // 서버 반환 URL 사용
            }
        } catch (err) {
            console.error("프로필 이미지 업로드/삭제 실패:", err);
            toast.error("프로필 이미지 처리 중 오류가 발생했습니다.");
            return;
        }

        // 서버로 보낼 최종 JSON
        const submitData = {
            userId: user.id,
            nickname: updatedForm.nickname,
            birthDate: updatedForm.birthDate,
            profileImageUrl,
            city: updatedForm.address.city,
            country: updatedForm.address.country,
            state: updatedForm.address.state,
            street: updatedForm.address.street,
            zipCode: updatedForm.address.zipCode,
            receiverPhone: updatedForm.address.phone,
        };

        try {
            const result = await updateUser({ user: submitData });
            console.log("서버 응답:", result);
            toast.success("내 정보가 수정되었습니다!");
        } catch (error) {
            console.error("회원 정보 수정 실패:", error);
            toast.error("회원 정보 수정 중 오류가 발생했습니다.");
        }
    };

    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-20 pt-8 pb-16">
            <h1 className="text-3xl font-bold mb-10 inline-block pb-2">내 정보 수정</h1>

            <form onSubmit={handleSubmit} className="border border-indigo-100 shadow-md rounded-lg p-6 space-y-6 bg-white">
                {/* 프로필 이미지 */}
                <div>
                    <label className="block mb-2 font-bold text-indigo-400">프로필 이미지</label>
                    <div className="flex items-center gap-4">
                        <div className="w-32 h-32 rounded-full border-2 border-indigo-300 overflow-hidden flex justify-center items-center bg-gray-100">
                            {preview ? (
                                <img src={preview} alt="미리보기" className="w-full h-full object-cover" />
                            ) : user?.profileImageUrl ? (
                                <img src={user.profileImageUrl} alt="기존 이미지" className="w-full h-full object-cover" />
                            ) : (
                                <span className="text-gray-400 text-sm text-center">이미지 없음</span>
                            )}
                        </div>
                        <label className="px-2 py-2 bg-indigo-500 text-white font-semibold rounded-xl cursor-pointer hover:bg-indigo-600 transition">
                            이미지 선택
                            <input type="file" name="profileImage" accept="image/*" onChange={handleChange} className="hidden" />
                        </label>
                    </div>
                </div>

                {/* 생년월일 */}
                <div>
                    <label className="block mb-2 font-bold text-indigo-400">생년월일</label>
                    <input type="date" name="birthDate" value={form.birthDate} onChange={handleChange} className="w-full p-3 border-2 border-indigo-300 rounded-xl focus:ring-2 focus:ring-indigo-400 outline-none" />
                </div>

                {/* 이메일 */}
                <div>
                    <label className="block mb-2 font-bold text-indigo-400">이메일</label>
                    <input type="email" name="email" value={form.email} readOnly className="w-full p-3 border-2 border-gray-300 rounded-xl bg-gray-100 text-gray-500 cursor-not-allowed" />
                </div>

                {/* 닉네임 */}
                <div>
                    <label className="block mb-2 font-bold text-indigo-400">닉네임</label>
                    <input type="text" name="nickname" value={form.nickname} onChange={handleChange} className="w-full p-3 border-2 border-indigo-300 rounded-xl focus:ring-2 focus:ring-indigo-400 outline-none" />
                </div>

                {/* 휴대폰 번호 */}
                <div>
                    <label className="block mb-2 font-bold text-indigo-400">휴대폰 번호</label>
                    <input type="text" name="address.phone" value={form.address.phone} onChange={handleChange} className="w-full p-3 border-2 border-indigo-300 rounded-xl focus:ring-2 focus:ring-indigo-400 outline-none" placeholder="010-1234-5678" />
                </div>

                {/* 주소 검색 */}
                <AddressSearch onComplete={({ fullAddress, zipCode }) => {
                    const [state, city, ...rest] = fullAddress.split(" ");
                    const street = rest.join(" ");
                    setForm(prev => ({
                        ...prev,
                        address: { ...prev.address, country: "대한민국", state, city, street, zipCode },
                    }));
                }} />

                {/* 도로명 주소 */}
                <div>
                    <label className="block mb-2 font-bold text-indigo-400">도로명 주소</label>
                    <input type="text" value={`${form.address.state} ${form.address.city} ${form.address.street}`} onChange={handleChange} className="w-full border-2 border-indigo-300 px-4 py-2 rounded bg-gray-100 text-indigo-700" />
                </div>

                {/* 우편번호 */}
                <div>
                    <label className="block mb-2 font-bold text-indigo-400">우편번호</label>
                    <input type="text" value={form.address.zipCode} onChange={handleChange} className="w-full border-2 border-indigo-300 px-4 py-2 rounded bg-gray-100 text-indigo-700" />
                </div>

                {/* 상세 주소 */}
                <div>
                    <label className="block mb-2 font-bold text-indigo-400">상세 주소</label>
                    <input type="text" name="detail" value={tempDetail} onChange={handleChange} className="w-full border-2 border-indigo-300 px-4 py-2 rounded focus:ring-2 focus:ring-indigo-400 outline-none bg-white text-indigo-700" placeholder="상세 주소 입력" />
                </div>

                {/* 저장 버튼 */}
                <div className="text-center mt-12">
                    <button type="submit" className="px-10 py-3 bg-indigo-500 text-white font-semibold rounded-xl shadow-lg hover:bg-indigo-600 transition-all">저장하기</button>
                </div>
            </form>
        </div>
    );
}
