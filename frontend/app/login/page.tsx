'use client';

import { Suspense, useState, FormEvent } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import Link from 'next/link';
import { Zap, ShieldCheck, KeyRound, Eye, EyeOff } from 'lucide-react';
import { useAuth } from '@/contexts/AuthContext';
import { Button, LabeledInput } from '@/components/ui';

function LoginFormContent() {
    const router = useRouter();
    const searchParams = useSearchParams();
    const { login, verify2Fa, isLoading: authLoading } = useAuth();

    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [showPassword, setShowPassword] = useState(false);
    const [error, setError] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);

    // Mandatory 2FA OTP Step
    const [challengeToken, setChallengeToken] = useState<string | null>(null);
    const [devOtpHint, setDevOtpHint] = useState<string | null>(null);
    const [otpCode, setOtpCode] = useState('');

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setError('');
        setIsSubmitting(true);

        try {
            const res = await login({ email, password });
            if (res.requiresTwoFactor && res.challengeToken) {
                setChallengeToken(res.challengeToken);
                setDevOtpHint(res.devOtpHint || null);
                setOtpCode('');
                return;
            }
            const redirectTo = searchParams.get('redirect') || (res.user.role !== 'BUYER' ? '/admin' : '/');
            router.push(redirectTo);
        } catch (err: any) {
            const serverMessage = err.response?.data?.message;
            setError(serverMessage || err.message || 'Đăng nhập thất bại');
        } finally {
            setIsSubmitting(false);
        }
    };

    const handleVerify2Fa = async (e: FormEvent) => {
        e.preventDefault();
        if (!challengeToken) return;
        setError('');
        setIsSubmitting(true);
        try {
            const res = await verify2Fa(challengeToken, otpCode);
            const redirectTo = searchParams.get('redirect') || (res.user.role !== 'BUYER' ? '/admin' : '/');
            router.push(redirectTo);
        } catch (err: any) {
            setError(err.response?.data?.message || 'Mã OTP không chính xác');
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <div className="min-h-[calc(100vh-140px)] flex items-center justify-center px-4 py-10">
            <div className="w-full max-w-md bg-white rounded-2xl shadow-lg border border-gray-100 overflow-hidden">
                <div className="bg-gradient-to-r from-[#d70018] to-[#ff5e00] px-6 py-6 text-white text-center space-y-1.5">
                    <div className="w-11 h-11 rounded-xl bg-white text-[#d70018] flex items-center justify-center mx-auto shadow">
                        {challengeToken ? <KeyRound className="w-6 h-6" /> : <Zap className="w-6 h-6 fill-[#d70018]" />}
                    </div>
                    <h1 className="text-xl font-extrabold">
                        {challengeToken ? 'Xác thực 2 lớp (2FA OTP)' : 'Đăng nhập EFSS'}
                    </h1>
                    <p className="text-xs text-white/90">
                        {challengeToken
                            ? 'Vui lòng nhập mã xác thực OTP 6 chữ số để hoàn tất đăng nhập'
                            : 'Đăng nhập để săn Flash Sale và theo dõi đơn hàng của bạn'}
                    </p>
                </div>

                <div className="p-6 sm:p-8 space-y-5">
                    {error && (
                        <div className="p-3 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm font-medium">
                            {error}
                        </div>
                    )}

                    {challengeToken ? (
                        <form onSubmit={handleVerify2Fa} className="space-y-4">
                            {devOtpHint && (
                                <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900 space-y-1">
                                    <div className="font-semibold">Mã OTP xác thực phiên đăng nhập ({email}):</div>
                                    <div className="font-mono font-extrabold text-[#d70018] text-lg tracking-widest">
                                        {devOtpHint}
                                    </div>
                                </div>
                            )}
                            <LabeledInput
                                label="Mã OTP (6 chữ số)"
                                type="text"
                                inputMode="numeric"
                                value={otpCode}
                                onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                                placeholder="Nhập 6 chữ số OTP"
                                required
                                maxLength={6}
                                autoFocus
                                disabled={isSubmitting}
                            />
                            <div className="flex gap-2">
                                <Button
                                    type="button"
                                    variant="outline"
                                    className="flex-1"
                                    onClick={() => {
                                        setChallengeToken(null);
                                        setDevOtpHint(null);
                                        setOtpCode('');
                                        setError('');
                                    }}
                                >
                                    Quay lại
                                </Button>
                                <Button
                                    type="submit"
                                    className="flex-[1.5] h-11 bg-[#d70018] hover:bg-[#b30014] text-white font-bold rounded-xl"
                                    isLoading={isSubmitting}
                                    disabled={isSubmitting || otpCode.length < 6}
                                >
                                    Xác nhận OTP
                                </Button>
                            </div>
                        </form>
                    ) : (
                        <>
                            <form onSubmit={handleSubmit} className="space-y-4">
                                <LabeledInput
                                    label="Email"
                                    type="email"
                                    value={email}
                                    onChange={(e) => setEmail(e.target.value)}
                                    placeholder="Nhập địa chỉ email của bạn"
                                    autoComplete="email"
                                    required
                                    disabled={isSubmitting}
                                />

                                <div className="space-y-1.5">
                                    <label className="block text-sm font-medium text-gray-700">Mật khẩu</label>
                                    <div className="relative">
                                        <input
                                            type={showPassword ? 'text' : 'password'}
                                            value={password}
                                            onChange={(e) => setPassword(e.target.value)}
                                            placeholder="Nhập mật khẩu"
                                            autoComplete="current-password"
                                            required
                                            disabled={isSubmitting}
                                            className="w-full h-10 px-3.5 pr-10 rounded-lg border border-gray-300 bg-white text-sm text-gray-900 placeholder:text-gray-400 focus:outline-none focus:ring-2 focus:ring-[#d70018]/25 focus:border-[#d70018] disabled:bg-gray-50"
                                        />
                                        <button
                                            type="button"
                                            onClick={() => setShowPassword((v) => !v)}
                                            aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                                            className="absolute right-2.5 top-1/2 -translate-y-1/2 text-gray-400 hover:text-gray-600 p-1 cursor-pointer"
                                        >
                                            {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                                        </button>
                                    </div>
                                </div>

                                <div className="flex items-center gap-2 px-3 py-2 rounded-xl bg-emerald-50/70 border border-emerald-200 text-xs text-emerald-900">
                                    <ShieldCheck className="w-4 h-4 text-emerald-600 shrink-0" />
                                    <span>Đăng nhập được bảo vệ bằng <strong>xác thực 2 lớp (2FA OTP)</strong>.</span>
                                </div>

                                <Button
                                    type="submit"
                                    className="w-full h-11 bg-[#d70018] hover:bg-[#b30014] text-white font-bold rounded-xl"
                                    isLoading={isSubmitting || authLoading}
                                    disabled={isSubmitting || authLoading}
                                >
                                    Tiếp tục đăng nhập
                                </Button>
                            </form>

                            <p className="text-center text-sm text-gray-600 pt-2 border-t border-gray-100">
                                Chưa có tài khoản?{' '}
                                <Link href="/register" className="text-[#d70018] hover:underline font-bold">
                                    Đăng ký ngay
                                </Link>
                            </p>
                        </>
                    )}
                </div>
            </div>
        </div>
    );
}

export default function LoginPage() {
    return (
        <Suspense fallback={<div className="min-h-[60vh]" />}>
            <LoginFormContent />
        </Suspense>
    );
}
