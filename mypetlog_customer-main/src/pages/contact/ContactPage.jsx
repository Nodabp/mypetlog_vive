import {useState} from "react";

export default function ContactPage() {
    const [activeIndex, setActiveIndex] = useState(null);


    const faqs = [
        {question: "배송은 얼마나 걸리나요?", answer: "보통 2~3일 이내에 배송됩니다."},
        {question: "반품 및 환불 절차는 어떻게 되나요?", answer: "마이페이지에서 신청 후, 안내에 따라 진행하시면 됩니다."},
        {question: "회원정보를 수정하려면 어떻게 하나요?", answer: "마이페이지 > 회원정보 수정에서 변경 가능합니다."},
    ];

    const [name, setName] = useState('');
    const [email, setEmail] = useState('');
    const [message, setMessage] = useState('');

    const handleSendEmail = () => {
        const subject = encodeURIComponent(`문의: ${name}`);
        const body = encodeURIComponent(`${message}\n\n답변 받을 이메일: ${email}`);
        const mailtoLink = `mailto:target-email@example.com?subject=${subject}&body=${body}`;

        window.location.href = mailtoLink;
    };

    return (
        <div className="flex justify-center min-h-screen bg-white">
            <div data-aos="fade-up" className="container mx-auto px-4 sm:px-6 lg:px-20 mb-10 pt-4">
                <div className="container mx-auto px-4 py-10">
                    <h1 className="text-3xl font-bold mb-6">고객센터</h1>
                    <p className="text-gray-700 mb-4">실시간 상담을 원하시면 오른쪽 하단의 채팅 버튼을 이용해주세요.</p>

                    <section className="mb-10">
                        <h2 className="text-xl font-semibold text-gray-800 mb-4">자주 묻는 질문</h2>
                        <ul className="space-y-4">
                            {faqs.map((faq, index) => (
                                <li key={index}>
                                    <button
                                        onClick={() => setActiveIndex(index === activeIndex ? null : index)}
                                        className="text-indigo-500 hover:underline text-left w-full"
                                    >
                                        {faq.question}
                                    </button>
                                    <div
                                        className={`mt-2 overflow-hidden transition-all duration-300 ${
                                            activeIndex === index ? "max-h-40 opacity-100" : "max-h-0 opacity-0"
                                        }`}
                                    >
                                        <p className="text-gray-700">{faq.answer}</p>
                                    </div>
                                </li>
                            ))}
                        </ul>
                    </section>


                    <section className="mb-10">
                        <h2 className="text-xl font-semibold text-gray-800 mb-2">문의하기</h2>
                        <form className="space-y-4" onSubmit={(e) => {
                            e.preventDefault();
                            handleSendEmail();
                        }}>
                            <div>
                                <label className="block text-sm font-medium text-gray-700">이름</label>
                                <input
                                    type="text"
                                    className="w-full border border-gray-300 rounded px-3 py-2"
                                    value={name}
                                    onChange={(e) => setName(e.target.value)}
                                />
                            </div>
                            <div>
                                <label className="block text-sm font-medium text-gray-700">이메일</label>
                                <input
                                    type="email"
                                    className="w-full border border-gray-300 rounded px-3 py-2"
                                    value={email}
                                    onChange={(e) => setEmail(e.target.value)}
                                />
                            </div>
                            <div>
                                <label className="block text-sm font-medium text-gray-700">문의 내용</label>
                                <textarea
                                    rows="5"
                                    className="w-full border border-gray-300 rounded px-3 py-2"
                                    value={message}
                                    onChange={(e) => setMessage(e.target.value)}
                                />
                            </div>
                            <button
                                type="submit"
                                className="bg-indigo-600 text-white px-6 py-2 rounded hover:bg-indigo-700 transition cursor-pointer"
                            >
                                문의 보내기
                            </button>
                        </form>
                    </section>


                    <section className="mb-6">
                        <h2 className="text-xl font-semibold text-gray-800 mb-2">연락처</h2>
                        <p className="text-gray-700">이메일: support@mypetlog.com</p>
                        <p className="text-gray-700">전화: 080-123-4567 (평일 09:00 ~ 18:00)</p>
                        <div className="mt-4">
                            <a
                                href="https://open.kakao.com/o/soTWSSPh"
                                target="_blank"
                                rel="noopener noreferrer"
                                className="inline-block bg-yellow-400 text-black px-4 py-2 rounded hover:bg-yellow-500 transition"
                            >
                                카카오톡 채널 상담하기
                            </a>
                        </div>
                    </section>
                </div>
            </div>
        </div>
    );
}