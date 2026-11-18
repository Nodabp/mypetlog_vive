import axios from 'axios';
import { API_SERVER_HOST } from '../api/apiSource.js';
import { getAccessToken, removeAccessToken, setAccessToken } from '../hooks/store/tokenStore.jsx';
import { useUserStore } from '../hooks/store/useUserStore.js';

// An isolated transport prevents recursive retries when refresh itself returns 401.
const refreshClient = axios.create({ withCredentials: true, headers: {'Content-Type': 'application/json'} });
let refreshPromise = null;
const publicPaths = new Set(['/api/signup', '/api/auth/login', '/api/auth/refresh', '/api/auth/logout']);

export function clearAuthentication() {
    removeAccessToken();
    useUserStore.getState().clearUser();
}

export function refreshAccess() {
    if (!refreshPromise) {
        const remember = localStorage.getItem('rememberMe') === 'true';
        refreshPromise = refreshClient.post(`${API_SERVER_HOST}/api/auth/refresh`, null)
            .then(response => {
                const token = response.data?.data?.accessToken;
                if (!response.data?.success || !token) throw new Error('Invalid refresh response');
                setAccessToken(token, remember);
                return response;
            })
            .catch(error => {
                clearAuthentication();
                throw error;
            })
            .finally(() => { refreshPromise = null; });
    }
    return refreshPromise;
}

function protectedApiRequest(config) {
    if (!config?.url) return false;
    const url = new URL(config.url, config.baseURL || window.location.origin);
    return url.origin === new URL(API_SERVER_HOST).origin &&
        url.pathname.startsWith('/api/') && !publicPaths.has(url.pathname);
}

// Existing modules use default Axios; auth handling is restricted to our API origin.
axios.interceptors.request.use(async config => {
    if (protectedApiRequest(config)) {
        if (refreshPromise) await refreshPromise;
        const token = getAccessToken();
        if (token) config.headers.Authorization = `Bearer ${token}`;
        else if (/^Bearer\s*(?:null|undefined)?$/i.test(config.headers.Authorization ?? '')) {
            delete config.headers.Authorization;
        }
    }
    return config;
});

axios.interceptors.response.use(response => response, async error => {
    const config = error.config;
    if (error.response?.status !== 401 || !protectedApiRequest(config) || !getAccessToken()) {
        return Promise.reject(error);
    }
    if (config._authRetried) {
        clearAuthentication();
        return Promise.reject(error);
    }
    config._authRetried = true;
    const sentToken = config.headers?.Authorization?.replace(/^Bearer /, '');
    if (sentToken === getAccessToken()) await refreshAccess();
    config.headers.Authorization = `Bearer ${getAccessToken()}`;
    return axios(config);
});
