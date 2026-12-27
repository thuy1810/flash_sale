'use client';

import {
    createContext,
    useContext,
    useState,
    useEffect,
    useCallback,
    ReactNode,
} from 'react';
import { api, setAccessToken, removeAccessToken } from '@/lib/api';
import { API_ENDPOINTS, STORAGE_KEYS } from '@/constants';
import type { User, AuthResponse, LoginCredentials, RegisterData } from '@/types';

interface AuthContextType {
    user: User | null;
    isLoading: boolean;
    isAuthenticated: boolean;
    isStaff: boolean;
    login: (credentials: LoginCredentials) => Promise<AuthResponse>;
    verify2Fa: (challengeToken: string, otpCode: string) => Promise<AuthResponse>;
    register: (data: RegisterData) => Promise<AuthResponse>;
    logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextType | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
    const [user, setUser] = useState<User | null>(null);
    const [isLoading, setIsLoading] = useState(true);

    useEffect(() => {
        const loadUser = async () => {
            const token = localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN);
            if (!token) {
                setIsLoading(false);
                return;
            }
            try {
                const response = await api.get<User>(API_ENDPOINTS.PROFILE);
                setUser(response.data);
            } catch {
                removeAccessToken();
            } finally {
                setIsLoading(false);
            }
        };
        loadUser();
    }, []);

    const login = useCallback(async (credentials: LoginCredentials) => {
        const response = await api.post<AuthResponse>(API_ENDPOINTS.LOGIN, credentials);
        const data = response.data;
        if (!data.requiresTwoFactor && data.accessToken) {
            setAccessToken(data.accessToken);
            setUser(data.user);
        }
        return data;
    }, []);

    const verify2Fa = useCallback(async (challengeToken: string, otpCode: string) => {
        const response = await api.post<AuthResponse>(API_ENDPOINTS.VERIFY_2FA, {
            challengeToken,
            otpCode,
        });
        const data = response.data;
        if (data.accessToken) {
            setAccessToken(data.accessToken);
            setUser(data.user);
        }
        return data;
    }, []);

    const register = useCallback(async (data: RegisterData) => {
        const response = await api.post<AuthResponse>(API_ENDPOINTS.REGISTER, data);
        const body = response.data;
        if (!body.requiresTwoFactor && body.accessToken) {
            setAccessToken(body.accessToken);
            setUser(body.user);
        }
        return body;
    }, []);

    const logout = useCallback(async () => {
        try {
            await api.post(API_ENDPOINTS.LOGOUT);
        } catch {
            // ignore
        }
        removeAccessToken();
        setUser(null);
    }, []);

    const isStaff = Boolean(user && user.role !== 'BUYER');

    return (
        <AuthContext.Provider
            value={{
                user,
                isLoading,
                isAuthenticated: !!user,
                isStaff,
                login,
                verify2Fa,
                register,
                logout,
            }}
        >
            {children}
        </AuthContext.Provider>
    );
}

export function useAuth(): AuthContextType {
    const context = useContext(AuthContext);
    if (!context) {
        throw new Error('useAuth must be used within an AuthProvider');
    }
    return context;
}
