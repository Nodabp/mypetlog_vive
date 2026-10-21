import React from "react";
import { FaExclamationTriangle } from "react-icons/fa";

class ErrorBoundary extends React.Component {
    constructor(props) {
        super(props);
        this.state = { hasError: false, errorMessage: "" };
    }

    static getDerivedStateFromError(error) {
        return { hasError: true, errorMessage: error.message };
    }

    componentDidCatch(error, errorInfo) {
        console.error("에러 발생:", error, errorInfo);
    }

    render() {
        if (this.state.hasError) {
            return (
                <div className="min-h-screen flex flex-col items-center justify-center px-4 space-y-6 md:flex-row md:space-y-0 relative">
                    {/* 그라데이션 배경 */}
                    <div className="absolute inset-0 bg-gradient-to-b from-indigo-50 to-white -z-20"></div>

                    {/* 이미지 */}
                    <div className="relative flex justify-center md:mr-16">
                        <div className="absolute w-72 h-72 md:w-110 md:h-110 bg-indigo-100 rounded-full opacity-40 z-0"></div>
                        <img
                            src="/error5.png"
                            alt="error"
                            className="w-60 h-60 md:w-96 md:h-96 object-cover rounded-full shadow-lg relative z-10 opacity-70"
                        />
                    </div>

                    {/* 텍스트 */}
                    <div className="flex flex-col items-center text-center space-y-4 max-w-md z-10">
                        <div className="flex items-center gap-4 justify-center">
                            <FaExclamationTriangle className="text-indigo-400 text-6xl md:text-8xl animate-pulse" />
                            <h1 className="text-5xl md:text-7xl font-bold text-indigo-400 drop-shadow-lg animate-pulse">
                                ERROR
                            </h1>
                        </div>
                        <p className="text-2xl md:text-4xl font-bold text-gray-500">
                            500 error
                        </p>
                        <p className="text-sm md:text-base font-semibold text-gray-400 max-w-xs md:max-w-md break-words text-center">
                            {this.state.errorMessage || "예상치 못한 에러가 발생했습니다"}
                        </p>
                        <button
                            onClick={() => window.location.href = "/"}
                            className="text-indigo-400 font-bold border-b-2 px-2 py-2 text-xl hover:text-indigo-500 transition cursor-pointer hover:scale-105 mt-2"
                        >
                            GO HOME
                        </button>
                    </div>
                </div>
            );
        }

        return this.props.children;
    }
}

export default ErrorBoundary;