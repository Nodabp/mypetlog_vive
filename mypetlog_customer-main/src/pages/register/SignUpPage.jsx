import {useState} from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { postSignUp } from "../../api/registerApi/signUpApi.js";
import AddressSearch from "../../components/common/AddressSearch.jsx";
import { FaPaw } from "react-icons/fa6";
import {toast, ToastContainer} from "react-toastify";

function SignUpPage() {
    const location = useLocation();
    const { termsAgreements } = location.state || {};
    const navigate = useNavigate();
    const [submitting, setSubmitting] = useState(false);
    const hasRequiredAgreements = Array.isArray(termsAgreements) &&
        ['TERMS001', 'TERMS002'].every(code =>
            termsAgreements.some(item => item.termCode === code && item.agreed === true));

    const [form, setForm] = useState({
        email: "",
        password: "",
        confirmPassword: "",
        nickname: "",
        birthDate: "",
        gender: "",
        receiverName: "",
        receiverPhone: "",
        isDefault: true,
        address: {
            country: "",
            state: "",
            city: "",
            street: "",
            zipCode: "",
            detail: "",
        },
    });

    const handleChange = (e) => {
        const { name, value } = e.target;

        if (name === "receiverPhone") {
            const phoneRegex = /^[0-9-]*$/;
            if (!phoneRegex.test(value)) return;
        }

        if (name.startsWith("address.")) {
            const key = name.split(".")[1];
            setForm((prev) => ({
                ...prev,
                address: { ...prev.address, [key]: value },
            }));
        } else {
            setForm((prev) => ({ ...prev, [name]: value }));
        }
    };

    const isEmailValid = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email);
    const isPhoneValid = /^01[016789]-\d{3,4}-\d{4}$/.test(form.receiverPhone);

    const isValid =
        form.email &&
        isEmailValid &&
        form.password &&
        form.confirmPassword &&
        form.password === form.confirmPassword &&
        form.birthDate &&
        form.gender &&
        form.nickname &&
        form.receiverName &&
        form.receiverPhone &&
        isPhoneValid;

    const handleSubmit = async (e) => {
        e.preventDefault();
        if (!isValid || !hasRequiredAgreements || submitting) return;
        setSubmitting(true);

        const payload = {
            email: form.email,
            password: form.password,
            nickname: form.nickname,
            birthDate: form.birthDate,
            gender: form.gender,
            termsAgreements,
            address: form.address.street ? form.address : null,
            receiverName: form.receiverName,
            receiverPhone: form.receiverPhone,
            isDefault: true,
        };

        try {
            const res = await postSignUp(payload);
            if (res.success) {
                toast.success(res.message);
                navigate("/login");
            } else {
                toast.error(res.message || "회원가입에 실패했습니다.");
            }
        } catch (err) {
            toast.error(err.response?.data?.message || "회원가입에 실패했습니다.");
        } finally {
            setSubmitting(false);
        }
    };

    if (!hasRequiredAgreements) return <div role="alert">
        필수 약관 동의가 필요합니다.
        <button onClick={() => navigate('/agree')}>약관 동의로 이동</button>
    </div>;

    return (
        <div className="bg-gradient-to-b from-indigo-100 via-indigo-200 via-purple-100 to-purple-200 min-h-screen flex items-start">
            <div className="max-w-md mx-auto px-4 py-10 w-full">
                <h1 className="text-3xl font-bold text-center mb-8 flex flex-col items-center gap-2">
                    <FaPaw className="text-4xl text-indigo-500" />
                    <span className="bg-gradient-to-r from-indigo-500 to-purple-500 bg-clip-text text-transparent">
                        회원가입
                    </span>
                </h1>

                <form
                    onSubmit={handleSubmit}
                    className="border border-indigo-50 shadow-indigo-100 shadow-md rounded-lg p-6 space-y-6 bg-white/80 backdrop-blur-sm"
                >
                    {/* 이름 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            <span className="text-indigo-500 mr-1">*</span>이름
                        </label>
                        <input
                            type="text"
                            name="receiverName"
                            value={form.receiverName}
                            onChange={handleChange}
                            className="w-full bg-white border-2 border-indigo-300 rounded px-4 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                            placeholder="홍길동"
                        />
                    </div>

                    {/* 생년월일 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            <span className="text-indigo-500 mr-1">*</span>생년월일
                        </label>
                        <input
                            type="date"
                            name="birthDate"
                            value={form.birthDate}
                            onChange={handleChange}
                            className="w-full text-indigo-400 font-medium bg-white border-2 border-indigo-300 rounded px-4 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                        />
                    </div>

                    {/* 성별 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            <span className="text-indigo-500 mr-1">*</span>성별
                        </label>
                        <div className="flex gap-3">
                            {/* 남성 */}
                            <label
                                className={`flex items-center justify-center px-4 py-1.5 rounded-full cursor-pointer text-sm font-medium transition-all duration-200
        ${
                                    form.gender === "male"
                                        ? "bg-indigo-500 text-white shadow-md"
                                        : "bg-white/60 border-2 border-indigo-300 text-indigo-500 hover:bg-indigo-100/80"
                                }`}
                            >
                                <input
                                    type="radio"
                                    name="gender"
                                    value="male"
                                    checked={form.gender === "male"}
                                    onChange={handleChange}
                                    className="hidden"
                                />
                                남성
                            </label>

                            {/* 여성 */}
                            <label
                                className={`flex items-center justify-center px-4 py-1.5 rounded-full cursor-pointer text-sm font-medium transition-all duration-200
        ${
                                    form.gender === "female"
                                        ? "bg-indigo-500 text-white shadow-md"
                                        : "bg-white/60 border-2 border-indigo-300 text-indigo-500 hover:bg-indigo-100/80"
                                }`}
                            >
                                <input
                                    type="radio"
                                    name="gender"
                                    value="female"
                                    checked={form.gender === "female"}
                                    onChange={handleChange}
                                    className="hidden"
                                />
                                여성
                            </label>
                        </div>
                    </div>



                    {/* 이메일 */}
                    <div>
                        {form.email && !isEmailValid && (
                            <p className="text-red-500 text-sm mt-2">
                                올바른 이메일 형식을 입력해주세요.
                            </p>
                        )}
                        <label className="block mb-2 font-bold text-indigo-400">
                            <span className="text-indigo-500 mr-1">*</span>이메일
                        </label>
                        <input
                            type="email"
                            name="email"
                            value={form.email}
                            onChange={handleChange}
                            className="w-full bg-white border-2 border-indigo-300 rounded px-4 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                            placeholder="이메일"
                        />
                    </div>

                    {/* 비밀번호 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            <span className="text-indigo-500 mr-1">*</span>비밀번호
                        </label>
                        <input
                            type="password"
                            name="password"
                            value={form.password}
                            onChange={handleChange}
                            className="w-full bg-white border-2 border-indigo-300 rounded px-4 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                            placeholder="비밀번호 입력"
                        />
                    </div>

                    {/* 비밀번호 확인 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            <span className="text-indigo-500 mr-1">*</span>비밀번호 확인
                        </label>
                        <input
                            type="password"
                            name="confirmPassword"
                            value={form.confirmPassword}
                            onChange={handleChange}
                            className="w-full bg-white border-2 border-indigo-300 rounded px-4 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                            placeholder="비밀번호 재입력"
                        />
                        {form.confirmPassword && form.password !== form.confirmPassword && (
                            <p className="text-red-500 text-sm mt-2">
                                비밀번호가 일치하지 않습니다.
                            </p>
                        )}
                    </div>

                    {/* 닉네임 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            <span className="text-indigo-500 mr-1">*</span>닉네임
                        </label>
                        <input
                            type="text"
                            name="nickname"
                            value={form.nickname}
                            onChange={handleChange}
                            className="w-full bg-white border-2 border-indigo-300 rounded px-4 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                            placeholder="닉네임"
                        />
                    </div>

                    {/* 휴대폰 번호 */}
                    <div>
                        {form.receiverPhone && !isPhoneValid && (
                            <p className="text-red-500 text-sm mt-2">
                                휴대폰 번호 형식이 올바르지 않습니다. 예: 010-1234-5678
                            </p>
                        )}
                        <label className="block mb-2 font-bold text-indigo-400">
                            <span className="text-indigo-500 mr-1">*</span>휴대폰 번호
                        </label>
                        <input
                            type="phone"
                            name="receiverPhone"
                            value={form.receiverPhone}
                            onChange={handleChange}
                            className="w-full bg-white border-2 border-indigo-300 rounded px-4 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                            placeholder="휴대폰 번호 입력"
                        />
                    </div>

                    {/* 주소 검색 */}
                    <AddressSearch
                        onComplete={({ fullAddress, zipCode }) => {
                            const [state, city, ...rest] = fullAddress.split(" ");
                            const street = rest.join(" ");

                            setForm((prev) => ({
                                ...prev,
                                address: {
                                    ...prev.address,
                                    country: "대한민국",
                                    state,
                                    city,
                                    street,
                                    zipCode,
                                },
                            }));
                        }}
                    />

                    {/* 도로명 주소 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            도로명 주소
                        </label>
                        <input
                            type="text"
                            value={`${form.address.state} ${form.address.city} ${form.address.street}`}
                            readOnly
                            className="w-full border-2 border-indigo-300 px-4 py-2 rounded bg-gray-100 text-indigo-700 hover:bg-gray-200 focus:outline-none focus:ring-2 focus:ring-blue-500"
                        />
                    </div>

                    {/* 우편번호 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            우편번호
                        </label>
                        <input
                            type="text"
                            value={form.address.zipCode}
                            readOnly
                            className="w-full border-2 border-indigo-300 px-4 py-2 rounded bg-gray-100 text-indigo-700 hover:bg-gray-200 focus:outline-none focus:ring-2 focus:ring-blue-500"
                        />
                    </div>

                    {/* 상세 주소 */}
                    <div>
                        <label className="block mb-2 font-bold text-indigo-400">
                            상세 주소
                        </label>
                        <input
                            type="text"
                            name="address.detail"
                            value={form.address.detail}
                            onChange={handleChange}
                            className="w-full bg-white border-2 border-indigo-300 rounded px-4 py-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
                            placeholder="아파트, 동/호수 등"
                        />
                    </div>

                    {/* 버튼 */}
                    <button
                        type="submit"
                        disabled={!isValid || submitting}
                        className={`w-full py-3 rounded font-semibold transition ${
                            isValid
                                ? "bg-indigo-500 text-white hover:bg-indigo-600"
                                : "bg-gray-300 text-gray-500 cursor-not-allowed"
                        }`}
                    >
                        회원가입
                    </button>
                </form>
            </div>
        </div>
    );
}

export default SignUpPage;
