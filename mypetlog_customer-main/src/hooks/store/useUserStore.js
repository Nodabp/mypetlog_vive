import { create } from "zustand";
import {removeAccessToken} from './tokenStore.jsx';

export const useUserStore = create((set) => ({
    user: null,
    rememberMe: false,

    setUser: (user, rememberMe = false) => {
        set({ user, rememberMe });

        const storage = rememberMe ? localStorage : sessionStorage;
        const other = rememberMe ? sessionStorage : localStorage;
        other.removeItem('user');
        storage.setItem("user", JSON.stringify(user));
        localStorage.setItem("rememberMe", rememberMe ? "true" : "false");
    },

    clearUser: () => {
        removeAccessToken();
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
        try {
            set({ user: storedUser ? JSON.parse(storedUser) : null, rememberMe: remember });
        } catch {
            storage.removeItem('user');
            set({ user: null, rememberMe: false });
        }
    },
}));
