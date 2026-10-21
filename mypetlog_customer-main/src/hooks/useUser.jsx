import { useState, useEffect } from "react";

export function useUser() {
    const [user, setUser] = useState(null);

    useEffect(() => {
        const storedUser = localStorage.getItem("user");
        if (storedUser) {
            try {
                setUser(JSON.parse(storedUser));
            } catch (err) {
                console.error("user 파싱 실패:", err);
                setUser(null);
            }
        }
    }, []);

    return user;
}
