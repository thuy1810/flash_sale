'use client';

import { useState, useEffect, FormEvent } from 'react';
import { ShieldAlert, RefreshCw, X } from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS } from '@/constants';
import { Button } from '@/components/ui';
import type { CaptchaChallenge } from '@/types';

interface CaptchaModalProps {
    open: boolean;
    onClose: () => void;
    onSolved: (token: string, answer: string) => void;
}

/**
 * NFR-08 & QAS-03: Modal xác minh người thật khi vượt ngưỡng Rate Limit (HTTP 429).
 */
export function CaptchaModal({ open, onClose, onSolved }: CaptchaModalProps) {
    const [challenge, setChallenge] = useState<CaptchaChallenge | null>(null);
    const [answer, setAnswer] = useState('');
    const [loading, setLoading] = useState(false);

    const loadChallenge = async () => {
        setLoading(true);
        try {
            const res = await api.get<CaptchaChallenge>(API_ENDPOINTS.CAPTCHA);
            setChallenge(res.data);
            setAnswer('');
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        if (open) loadChallenge();
    }, [open]);

    if (!open) return null;

    const handleSubmit = (e: FormEvent) => {
        e.preventDefault();
        if (!challenge || !answer.trim()) return;
        onSolved(challenge.captchaToken, answer.trim());
    };

    return (
        <div className="fixed inset-0 z-50 bg-black/55 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl shadow-2xl w-full max-w-sm overflow-hidden">
                <div className="bg-gradient-to-r from-[#d70018] to-[#ff5e00] px-5 py-4 text-white flex items-center justify-between">
                    <div className="flex items-center gap-2 font-extrabold text-sm">
                        <ShieldAlert className="w-5 h-5 text-amber-300" />
                        <span>Xác minh người thật (Chống Bot)</span>
                    </div>
                    <button type="button" onClick={onClose} className="p-1 rounded hover:bg-white/20 cursor-pointer">
                        <X className="w-4 h-4" />
                    </button>
                </div>
                <form onSubmit={handleSubmit} className="p-5 space-y-4">
                    <p className="text-xs text-gray-600 leading-relaxed">
                        Hệ thống phát hiện tần suất gửi yêu cầu mua nhanh bất thường (&gt; 5 req/s). Vui lòng giải phép tính bên dưới để tiếp tục đặt hàng:
                    </p>
                    <div className="flex items-center justify-between rounded-xl bg-amber-50 border border-amber-200 px-4 py-3">
                        <span className="font-mono text-xl font-extrabold text-[#d70018]">
                            {loading ? 'Đang tải...' : challenge?.question}
                        </span>
                        <button
                            type="button"
                            onClick={loadChallenge}
                            title="Đổi câu hỏi"
                            className="p-1.5 rounded-lg hover:bg-amber-100 text-amber-700 cursor-pointer"
                        >
                            <RefreshCw className="w-4 h-4" />
                        </button>
                    </div>
                    <input
                        type="text"
                        required
                        autoFocus
                        value={answer}
                        onChange={(e) => setAnswer(e.target.value)}
                        placeholder="Nhập đáp án số..."
                        className="w-full h-10 px-3 rounded-xl border border-gray-200 focus:outline-none focus:border-[#d70018] font-mono text-sm"
                    />
                    <div className="flex justify-end gap-2">
                        <Button type="button" variant="outline" onClick={onClose}>
                            Hủy
                        </Button>
                        <Button type="submit" className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold">
                            Xác minh &amp; Mua ngay
                        </Button>
                    </div>
                </form>
            </div>
        </div>
    );
}
