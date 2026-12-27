'use client';

import { useState, FormEvent } from 'react';
import { useRouter } from 'next/navigation';
import Link from 'next/link';
import { Zap, KeyRound, ShieldCheck } from 'lucide-react';
import { useAuth } from '@/contexts/AuthContext';
import { Button, LabeledInput } from '@/components/ui';

export default function RegisterPage() {
    const router = useRouter();
    const { register, verify2Fa, isLoading: authLoading } = useAuth();

    const [name, setName] = useState('');
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [confirmPassword, setConfirmPassword] = useState('');
    const [error, setError] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);

    // 2FA OTP verification step
    const [challengeToken, setChallengeToken] = useState<string | null>(null);
    const [devOtpHint, setDevOtpHint] = useState<string | null>(null);
    const [otpCode, setOtpCode] = useState('');

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setError('');

        if (password !== confirmPassword) {
            setError('Mật khẩu xác nhận không khớp');
            return;
        }

        setIsSubmitting(true);

        try {
            const res = await register({ name, email, password, twoFactorEnabled: true });
            if (res.requiresTwoFactor && res.challengeToken) {
                setChallengeToken(res.challengeToken);
                setDevOtpHint(res.devOtpHint || null);
                setOtpCode('');
                return;
            }
            router.push('/');
        } catch (err: any) {
            setError(err?.response?.data?.message || (err instanceof Error ? err.message : 'Đăng ký thất bại'));
        } finally {
            setIsSubmitting(false);
        }
    };

    const handleVerifyOtp = async (e: FormEvent) => {
        e.preventDefault();
        if (!challengeToken) return;
        setError('');
        setIsSubmitting(true);
        try {
            await verify2Fa(challengeToken, otpCode);
            router.push('/');
        } catch (err: any) {
            setError(err?.response?.data?.message || 'Mã OTP không chính xác hoặc đã hết hạn');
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
                        {challengeToken ? 'Xác thực 2 lớp (2FA OTP)' : 'Tạo tài khoản EFSS'}
                    </h1>
                    <p className="text-xs text-white/90">
                        {challengeToken
                            ? 'Nhập mã xác thực 6 chữ số để hoàn tất đăng ký và kích hoạt bảo mật 2 lớp'
                            : 'Tham gia săn Deal Flash Sale chính hãng giảm đến 38%'}
                    </p>
                </div>

                <div className="p-6 sm:p-8 space-y-5">
                    {error && (
                        <div className="p-3 bg-red-50 border border-red-200 text-[#d70018] rounded-xl text-sm font-medium">
                            {error}
                        </div>
                    )}

                    {challengeToken ? (
                        <form onSubmit={handleVerifyOtp} className="space-y-4">
                            <div className="rounded-xl bg-amber-50 border border-amber-200 p-3.5 text-xs text-amber-900 space-y-1">
                                <div className="font-bold">Mã OTP xác thực cho {email}:</div>
                                {devOtpHint ? (
                                    <div className="font-mono text-lg font-extrabold tracking-widest text-[#d70018]">
                                        {devOtpHint}
                                    </div>
                                ) : (
                                    <div>Vui lòng kiểm tra mã OTP 6 chữ số được gửi tới bạn.</div>
                                )}
                            </div>

                            <LabeledInput
                                label="Mã OTP (6 chữ số)"
                                type="text"
                                inputMode="numeric"
                                value={otpCode}
                                onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                                placeholder="Nhập 6 chữ số OTP"
                                maxLength={6}
                                autoFocus
                                required
                                disabled={isSubmitting}
                            />

                            <div className="flex gap-2">
                                <Button
                                    type="button"
                                    variant="outline"
                                    className="flex-1"
                                    onClick={() => {
                                        setChallengeToken(null);
                                        setOtpCode('');
                                        setError('');
                                    }}
                                >
                                    Quay lại
                                </Button>
                                <Button
                                    type="submit"
                                    className="flex-[1.5] bg-[#d70018] hover:bg-[#b30014] text-white font-bold"
                                    isLoading={isSubmitting}
                                    disabled={isSubmitting}
                                >
                                    Xác nhận &amp; Vào trang chủ
                                </Button>
                            </div>
                        </form>
                    ) : (
                        <>
                            <form onSubmit={handleSubmit} className="space-y-4">
                                <LabeledInput
                                    label="Họ và tên"
                                    type="text"
                                    value={name}
                                    onChange={(e) => setName(e.target.value)}
                                    placeholder="Nguyễn Văn A"
                                    required
                                    disabled={isSubmitting}
                                />

                                <LabeledInput
                                    label="Email"
                                    type="email"
                                    value={email}
                                    onChange={(e) => setEmail(e.target.value)}
                                    placeholder="email@example.com"
                                    required
                                    disabled={isSubmitting}
                                />

                                <LabeledInput
                                    label="Mật khẩu"
                                    type="password"
                                    value={password}
                                    onChange={(e) => setPassword(e.target.value)}
                                    placeholder="••••••••"
                                    required
                                    minLength={6}
                                    disabled={isSubmitting}
                                />

                                <LabeledInput
                                    label="Xác nhận mật khẩu"
                                    type="password"
                                    value={confirmPassword}
                                    onChange={(e) => setConfirmPassword(e.target.value)}
                                    placeholder="••••••••"
                                    required
                                    disabled={isSubmitting}
                                />

                                <div className="flex items-start gap-2.5 p-3 rounded-xl bg-emerald-50/70 border border-emerald-200">
                                    <ShieldCheck className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
                                    <div className="text-xs text-emerald-950 leading-relaxed">
                                        <span className="font-bold block">
                                            Xác thực 2 lớp (2FA OTP) — Bắt buộc
                                        </span>
                                        <span className="text-emerald-800/90">
                                            Mọi tài khoản đều yêu cầu nhập mã OTP 6 chữ số để hoàn tất đăng ký và mỗi lần đăng nhập.
                                        </span>
                                    </div>
                                </div>

                                <Button
                                    type="submit"
                                    className="w-full h-11 bg-[#d70018] hover:bg-[#b30014] text-white font-bold rounded-xl"
                                    isLoading={isSubmitting || authLoading}
                                    disabled={isSubmitting || authLoading}
                                >
                                    Đăng ký ngay
                                </Button>
                            </form>

                            <p className="text-center text-sm text-gray-600">
                                Đã có tài khoản?{' '}
                                <Link href="/login" className="text-[#d70018] hover:underline font-bold">
                                    Đăng nhập
                                </Link>
                            </p>
                        </>
                    )}
                </div>
            </div>
        </div>
    );
}
