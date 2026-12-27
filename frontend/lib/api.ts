/**
 * API Client với Axios + Silent JWT Refresh (Table 3.6) + Vietnamese Error Toast
 */

import axios from 'axios';
import { toast } from 'sonner';
import { getApiBaseUrl, API_ENDPOINTS, STORAGE_KEYS } from '@/constants';

const api = axios.create({
    withCredentials: true,
    headers: {
        'Content-Type': 'application/json',
    },
});

api.interceptors.request.use((config) => {
    config.baseURL = getApiBaseUrl();
    if (typeof window !== 'undefined') {
        const token = localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN);
        if (token) {
            config.headers.Authorization = `Bearer ${token}`;
        }
    }
    return config;
});

let refreshPromise: Promise<string | null> | null = null;

api.interceptors.response.use(
    (response) => response,
    async (error) => {
        const originalConfig = error.config || {};
        const url: string = originalConfig.url || '';
        const isAuthUrl =
            url.includes('/auth/login') ||
            url.includes('/auth/register') ||
            url.includes('/auth/verify-2fa') ||
            url.includes('/auth/refresh');

        // Silent Refresh on 401 (once per request)
        if (error.response?.status === 401 && !isAuthUrl && !originalConfig._retried && typeof window !== 'undefined') {
            originalConfig._retried = true;
            try {
                if (!refreshPromise) {
                    refreshPromise = axios
                        .post(`${getApiBaseUrl()}${API_ENDPOINTS.REFRESH}`, {}, { withCredentials: true })
                        .then((r) => {
                            const newToken = r.data?.accessToken || null;
                            if (newToken) setAccessToken(newToken);
                            return newToken;
                        })
                        .catch(() => null)
                        .finally(() => {
                            refreshPromise = null;
                        });
                }
                const newToken = await refreshPromise;
                if (newToken) {
                    originalConfig.headers = originalConfig.headers || {};
                    originalConfig.headers.Authorization = `Bearer ${newToken}`;
                    return api(originalConfig);
                }
            } catch {
                // fall through to logout
            }
            localStorage.removeItem(STORAGE_KEYS.ACCESS_TOKEN);
            window.location.href = '/login';
            return Promise.reject(error);
        }

        // Show Vietnamese server error toast (skip auth forms & CAPTCHA 429 handled by modal)
        const isCaptchaChallenge = error.response?.status === 429 && error.response?.data?.requireCaptcha;
        if (!isAuthUrl && !isCaptchaChallenge && error.response) {
            const message = error.response.data?.message || 'Đã xảy ra lỗi hệ thống';
            toast.error(message);
        }

        return Promise.reject(error);
    }
);

export function setAccessToken(token: string): void {
    if (typeof window !== 'undefined') {
        localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, token);
    }
}

export function removeAccessToken(): void {
    if (typeof window !== 'undefined') {
        localStorage.removeItem(STORAGE_KEYS.ACCESS_TOKEN);
    }
}

export { api };
