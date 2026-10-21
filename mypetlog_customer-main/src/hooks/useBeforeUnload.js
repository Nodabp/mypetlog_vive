import { useEffect } from "react";

const useBeforeUnload = (callback) => {
    useEffect(() => {
        const handler = (event) => {
            callback();
        };

        window.addEventListener("beforeunload", handler);
        return () => {
            window.removeEventListener("beforeunload", handler);
        };
    }, [callback]);
};

export default useBeforeUnload;
