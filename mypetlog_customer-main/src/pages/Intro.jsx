import { useEffect, useState } from "react";
import "./Intro.css"; // 별도 CSS로 애니메이션 관리

const messages = ["당신을", "반려동물을", "위한 선택", "MYPETLOG"];

export default function Intro({ onFinish }) {
    const [step, setStep] = useState(0);
    const [fade, setFade] = useState(true);

    useEffect(() => {
        if (step < messages.length) {
            const fadeOutTimer = setTimeout(() => setFade(false), 800);
            const nextStepTimer = setTimeout(() => {
                setStep(step + 1);
                setFade(true);
            }, 1000);
            return () => {
                clearTimeout(fadeOutTimer);
                clearTimeout(nextStepTimer);
            };
        } else {
            const finishTimer = setTimeout(() => onFinish(), 1000);
            return () => clearTimeout(finishTimer);
        }
    }, [step]);

    return (
        <div className="flex items-center justify-center h-screen bg-white">
            <h1 className={`text-4xl font-bold text-gray-800 transition-opacity duration-500 ${fade ? "fade-in" : "fade-out"}`}>
                {messages[step]}
            </h1>
        </div>
    );
}