import {useEffect, useState} from "react";
import {useNavigate} from "react-router-dom";
import {FaCheckCircle} from "react-icons/fa";
import {motion} from "framer-motion"

export function Complete() {
    const navigate = useNavigate();
    const [countdown, setCountdown] = useState(5);

    // 1초마다 countdown 감소
    useEffect(() => {
    	const timer = setInterval(() => {
    		setCountdown((prev) => Math.max(prev - 1, 0));
    	}, 1000);

    	return () => clearInterval(timer);
    }, []);

    // countdown이 0이 되면 메인 페이지로 이동
    useEffect(() => {
        if (countdown <= 0) {
            navigate("/");
        }
    }, [countdown, navigate]);

    return (
        <div className="min-h-screen flex items-center justify-center bg-gray-100 px-4 pt-10 pb-10">
            <motion.div
                className="relative bg-white w-full max-w-md text-center p-8 overflow-hidden"
                initial={{y: -50, opacity: 0}}
                animate={{y: 0, opacity: 1}}
                transition={{duration: 0.8, ease: "easeOut"}}
            >
                {/* 상단 원형 컷팅 여러 개 */}
                <div className="absolute top-0 left-0 w-full flex justify-between -translate-y-1/2 px-2">
                    {Array.from({length: 20}).map((_, i) => (
                        <div
                            key={i}
                            className="w-4 h-4 bg-gray-100 rounded-full"
                        />
                    ))}
                </div>

                {/* 하단 원형 컷팅 여러 개 */}
                <div className="absolute bottom-0 left-0 w-full flex justify-between translate-y-1/2 px-2">
                    {Array.from({length: 20}).map((_, i) => (
                        <div
                            key={i}
                            className="w-4 h-4 bg-gray-100 rounded-full"
                        />
                    ))}
                </div>

                <img src="/payImg.png" alt="payImg"/>

                <div className="flex justify-center">
                    {/* 체크 아이콘 튀기기 */}
                    <motion.div
                        initial={{y: -50, scale: 0}}
                        animate={{y: [0, -10, 0], scale: [0, 1.2, 1]}}
                        transition={{type: "tween", duration: 0.6, delay: 0.8}}
                        className="mx-auto mb-6"
                    >
                        <FaCheckCircle className="text-indigo-500 text-6xl drop-shadow-lg"/>
                    </motion.div>
                </div>

                {/* 영수증 내용 */}
                <h1 className="text-2xl font-bold mb-4">주문 완료</h1>

                <hr className="border-dashed border-gray-300 my-2" />

                <p className="text-lg mb-2">이용해 주셔서 감사합니다.</p>

                <hr className="border-dashed border-gray-300 my-2" />

                <p className="text-sm text-gray-600 pt-2 pb-2">{countdown}초 후 메인 페이지로 이동합니다.</p>

                <img src="/tossImg2.png" alt="tossImg" className="w-50 h-auto mx-auto mt-4" />
            </motion.div>
        </div>

    );
}