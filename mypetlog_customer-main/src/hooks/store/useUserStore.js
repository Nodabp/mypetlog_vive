import { create } from "zustand";

export const useUserStore = create((set, get) => ({
    user: null,
    rememberMe: false,

    setUser: (user, rememberMe = false) => {
        set({ user, rememberMe });

        const storage = rememberMe ? localStorage : sessionStorage;
        storage.setItem("user", JSON.stringify(user));
        localStorage.setItem("rememberMe", rememberMe ? "true" : "false");
    },

    clearUser: () => {
        set({ user: null, rememberMe: false });
        localStorage.removeItem("user");
        localStorage.removeItem("rememberMe");
        localStorage.removeItem("accessToken");

        sessionStorage.removeItem("accessToken");
        sessionStorage.removeItem("user");

    },

    restoreUser: () => {
        const remember = localStorage.getItem("rememberMe") === "true";
        const storage = remember ? localStorage : sessionStorage;
        const storedUser = storage.getItem("user");
        if (storedUser) set({ user: JSON.parse(storedUser), rememberMe: remember });
    },
}));
