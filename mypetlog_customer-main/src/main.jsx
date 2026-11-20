import './components/common/playground-pages.css';
import {createRoot} from "react-dom/client";
import {QueryClient, QueryClientProvider} from "@tanstack/react-query";
import App from "./App";
import "@fontsource/noto-sans-kr";
import "@fontsource/jua/korean-400.css";
import {ToastContainer} from "react-toastify";
import 'react-toastify/dist/ReactToastify.css';
import "./index.css";
import Error from "./pages/error/Error.jsx";
import ErrorBoundary from "./pages/error/ErrorBoundary.jsx";

const queryClient = new QueryClient();

createRoot(document.getElementById("root")).render(
    <QueryClientProvider client={queryClient}>
        <ErrorBoundary>
        <App/>
        <ToastContainer position="top-center"
                        autoClose={3000}
        />
        </ErrorBoundary>
    </QueryClientProvider>
);
