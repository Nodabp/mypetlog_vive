// 외부로 보낼수 있는 값 선언

export const ACCESS_KEY = "accessToken";
export const ACCESS_EXP_KEY = "accessTokenExp"; // ISO string of expiration
export const REMEMBER_KEY = "rememberMe";


function decodeJwtPayload(token) {
    /* JWT 디코딩 (base64url) 안전한 파싱용 */
    if (!token) return null;
    try {
        const parts = token.split(".");
        if (parts.length < 2) return null;
        const payload = parts[1];
        // base64url -> base64
        const b64 = payload.replace(/-/g, "+").replace(/_/g, "/");
        const padded = b64.padEnd(Math.ceil(b64.length / 4) * 4, "=");
        const json = atob(padded);
        return JSON.parse(json);
    } catch (err) {
        console.error("Failed to decode JWT payload", err);
        return null;
    }
}

export function setAccessToken(token, remember = false) {
    /* 액세스 토큰 저장 */
    if (!token) {
        // remove from both storages
        sessionStorage.removeItem(ACCESS_KEY);
        sessionStorage.removeItem(ACCESS_EXP_KEY);
        localStorage.removeItem(ACCESS_KEY);
        localStorage.removeItem(ACCESS_EXP_KEY);
        return;
    }

    const payload = decodeJwtPayload(token);
    const expSec = payload && payload.exp ? payload.exp : null;
    const expIso = expSec ? new Date(expSec * 1000).toISOString() : null;

    const storage = remember ? localStorage : sessionStorage;
    // remove from the other storage first
    const other = remember ? sessionStorage : localStorage;
    other.removeItem(ACCESS_KEY);
    other.removeItem(ACCESS_EXP_KEY);

    storage.setItem(ACCESS_KEY, token);
    if (expIso) storage.setItem(ACCESS_EXP_KEY, expIso);

    // persist remember flag to localStorage (so across sessions we know user's intent)
    localStorage.setItem(REMEMBER_KEY, remember ? "true" : "false");
}

export function getAccessToken() {
    // 세션 또는 로컬에서 액세스 토큰 얻기
    return sessionStorage.getItem(ACCESS_KEY) || localStorage.getItem(ACCESS_KEY) || null;
}

export function getTokenExpiration(token = null) {
    /* 토큰 유효기간 확인 */
    const t = token || getAccessToken();
    if (!t) return null;
    // read stored expiration (ISO) first
    const remember = localStorage.getItem(REMEMBER_KEY) === "true";
    const storage = remember ? localStorage : sessionStorage;
    const iso = storage.getItem(ACCESS_EXP_KEY);
    if (iso) return new Date(iso);

    // fallback decode from token
    const payload = decodeJwtPayload(t);
    if (payload && payload.exp) return new Date(payload.exp * 1000);

    return null;
}

export function removeAccessToken() {
    sessionStorage.removeItem(ACCESS_KEY);
    sessionStorage.removeItem(ACCESS_EXP_KEY);
    localStorage.removeItem(ACCESS_KEY);
    localStorage.removeItem(ACCESS_EXP_KEY);
    localStorage.removeItem(REMEMBER_KEY);
}
