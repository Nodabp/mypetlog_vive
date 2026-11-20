import React from "react";
import ErrorPage from "./Error.jsx";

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
            return <ErrorPage errorCode="오류" textContent="화면을 불러오지 못했어요. 홈에서 다시 시작해 주세요."/>;
        }

        return this.props.children;
    }
}

export default ErrorBoundary;