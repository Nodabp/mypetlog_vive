import { useState, useEffect } from "react";

export function ImageSlider() {
    const images = [
        "/1755343169759.png",
        "/1755343183235.png",
        "/1755343194327.png"
    ];

    const [currentIndex, setCurrentIndex] = useState(0);

    useEffect(() => {
        const interval = setInterval(() => {
            setCurrentIndex((prevIndex) =>
                prevIndex === images.length - 1 ? 0 : prevIndex + 1
            );
        }, 5000);

        return () => clearInterval(interval);
    }, [images.length]);

    return (
        <div className="relative w-full overflow-hidden h-[400px]">
            {/* 이미지 래퍼 */}
            <div
                className="flex transition-transform duration-700"
                style={{ transform: `translateX(-${currentIndex * 100}%)` }}
            >
                {images.map((src, idx) => (
                    <img
                        key={idx}
                        src={src}
                        alt={`slide-${idx}`}
                        className="w-full h-[400px] object-cover flex-shrink-0 brightness-50"
                    />
                ))}
            </div>

            {/* 인디케이터 버튼 */}
            <div className="absolute bottom-4 left-1/2 -translate-x-1/2 flex space-x-3">
                {images.map((_, idx) => (
                    <button
                        key={idx}
                        onClick={() => setCurrentIndex(idx)}
                        className={`w-2 h-2 rounded-full ${
                            currentIndex === idx ? "bg-white" : "bg-gray-400"
                        }`}
                    />
                ))}
            </div>
        </div>
    );
}