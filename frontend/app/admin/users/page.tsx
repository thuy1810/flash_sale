'use client';

import { useState, useEffect, useCallback, FormEvent } from 'react';
import { toast } from 'sonner';
import { Users, UserPlus, Unlock, ShieldCheck } from 'lucide-react';
import { api } from '@/lib/api';
import { API_ENDPOINTS, ROLE_LABELS } from '@/constants';
import { Button, Badge, PageSpinner } from '@/components/ui';
import type { User, UserRole } from '@/types';

const ALL_ROLES: UserRole[] = ['BUYER', 'MERCHANDISER', 'SALES_SUPPORT', 'OPERATIONS', 'ADMIN'];

export default function AdminUsersPage() {
    const [users, setUsers] = useState<User[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [showCreate, setShowCreate] = useState(false);

    const [fullName, setFullName] = useState('');
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [role, setRole] = useState<UserRole>('MERCHANDISER');

    const loadUsers = useCallback(async () => {
        try {
            const res = await api.get<User[]>(API_ENDPOINTS.ADMIN_USERS);
            setUsers(res.data);
        } finally {
            setIsLoading(false);
        }
    }, []);

    useEffect(() => {
        loadUsers();
    }, [loadUsers]);

    const handleCreate = async (e: FormEvent) => {
        e.preventDefault();
        try {
            await api.post(API_ENDPOINTS.ADMIN_USERS, { fullName, email, password, role, twoFactorEnabled: true });
            toast.success(`Đã tạo tài khoản ${email} (${role})`);
            setShowCreate(false);
            setFullName('');
            setEmail('');
            setPassword('');
            loadUsers();
        } catch {
            // handled
        }
    };

    const handleUpdate = async (u: User, patch: Partial<{ role: UserRole; isActive: boolean; twoFactorEnabled: boolean }>) => {
        try {
            await api.patch(API_ENDPOINTS.ADMIN_USER_DETAIL(u.id), patch);
            toast.success(`Đã cập nhật tài khoản ${u.email}`);
            loadUsers();
        } catch {
            // handled
        }
    };

    const handleUnlock = async (u: User) => {
        try {
            await api.patch(API_ENDPOINTS.ADMIN_USER_UNLOCK(u.id));
            toast.success(`Đã mở khóa tài khoản ${u.email}`);
            loadUsers();
        } catch {
            // handled
        }
    };

    if (isLoading) return <PageSpinner />;

    return (
        <div className="space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                    <h1 className="text-2xl font-extrabold text-gray-900 flex items-center gap-2">
                        <Users className="w-6 h-6 text-[#d70018]" />
                        Quản lý Tài khoản &amp; Phân quyền
                    </h1>
                    <p className="text-xs text-gray-500 mt-0.5">
                        Quản trị vai trò người dùng, xác thực 2 bước (2FA OTP) và trạng thái khóa/mở khóa tài khoản
                    </p>
                </div>
                <Button onClick={() => setShowCreate((v) => !v)} className="bg-[#d70018] hover:bg-[#b30014] text-white font-bold gap-1.5 self-start">
                    <UserPlus className="w-4 h-4" />
                    Thêm tài khoản
                </Button>
            </div>

            {showCreate && (
                <form onSubmit={handleCreate} className="bg-red-50/40 border border-red-200 rounded-2xl p-4 grid grid-cols-1 sm:grid-cols-4 gap-3 items-end text-xs">
                    <div>
                        <label className="block font-bold text-gray-700 mb-1">Họ tên *</label>
                        <input type="text" required value={fullName} onChange={(e) => setFullName(e.target.value)} className="w-full h-9 px-2.5 rounded-lg border border-gray-300 bg-white" />
                    </div>
                    <div>
                        <label className="block font-bold text-gray-700 mb-1">Email *</label>
                        <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} className="w-full h-9 px-2.5 rounded-lg border border-gray-300 bg-white" />
                    </div>
                    <div>
                        <label className="block font-bold text-gray-700 mb-1">Mật khẩu *</label>
                        <input type="password" required minLength={6} value={password} onChange={(e) => setPassword(e.target.value)} className="w-full h-9 px-2.5 rounded-lg border border-gray-300 bg-white" />
                    </div>
                    <div>
                        <label className="block font-bold text-gray-700 mb-1">Vai trò RBAC *</label>
                        <select value={role} onChange={(e) => setRole(e.target.value as UserRole)} className="w-full h-9 px-2 rounded-lg border border-gray-300 bg-white">
                            {ALL_ROLES.map((r) => <option key={r} value={r}>{ROLE_LABELS[r]} ({r})</option>)}
                        </select>
                    </div>
                    <div className="sm:col-span-4 flex flex-wrap items-center justify-between gap-2 pt-1">
                        <span className="inline-flex items-center gap-1.5 font-semibold text-emerald-700">
                            <ShieldCheck className="w-4 h-4" />
                            Xác thực 2 lớp (2FA OTP): Bắt buộc cho mọi tài khoản
                        </span>
                        <div className="flex gap-2">
                            <Button type="button" variant="outline" size="sm" onClick={() => setShowCreate(false)}>Hủy</Button>
                            <Button type="submit" size="sm" className="bg-[#d70018] text-white">Tạo tài khoản</Button>
                        </div>
                    </div>
                </form>
            )}

            <div className="rounded-xl border border-gray-200 overflow-x-auto">
                <table className="w-full text-left border-collapse text-xs">
                    <thead className="bg-gray-50 border-b border-gray-200 text-[11px] font-bold uppercase text-gray-500">
                        <tr>
                            <th className="px-4 py-3">Tài khoản</th>
                            <th className="px-3 py-3">Vai trò (RBAC)</th>
                            <th className="px-3 py-3 text-center">2FA OTP</th>
                            <th className="px-3 py-3 text-center">Trạng thái</th>
                            <th className="px-3 py-3 text-right">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100">
                        {users.map((u) => {
                            const isLockedOut = u.lockedUntil && new Date(u.lockedUntil) > new Date();
                            return (
                                <tr key={u.id} className="hover:bg-red-50/20">
                                    <td className="px-4 py-3">
                                        <div className="font-bold text-gray-900">{u.fullName || u.name}</div>
                                        <div className="text-[11px] text-gray-400">{u.email}</div>
                                    </td>
                                    <td className="px-3 py-3">
                                        <select
                                            value={u.role}
                                            onChange={(e) => handleUpdate(u, { role: e.target.value as UserRole })}
                                            className="h-8 px-2 rounded-lg border border-gray-200 bg-white font-semibold"
                                        >
                                            {ALL_ROLES.map((r) => (
                                                <option key={r} value={r}>{ROLE_LABELS[r]} ({r})</option>
                                            ))}
                                        </select>
                                    </td>
                                    <td className="px-3 py-3 text-center">
                                        <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full font-bold bg-emerald-50 text-emerald-700">
                                            <ShieldCheck className="w-3 h-3" />
                                            BẮT BUỘC
                                        </span>
                                    </td>
                                    <td className="px-3 py-3 text-center">
                                        {isLockedOut ? (
                                            <Badge variant="danger">Khóa 15p (Sai MK)</Badge>
                                        ) : u.isActive ? (
                                            <Badge variant="success">Hoạt động</Badge>
                                        ) : (
                                            <Badge variant="danger">Đã khóa</Badge>
                                        )}
                                    </td>
                                    <td className="px-3 py-3 text-right space-x-1.5 whitespace-nowrap">
                                        {isLockedOut && (
                                            <button
                                                type="button"
                                                onClick={() => handleUnlock(u)}
                                                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-amber-50 hover:bg-amber-100 text-amber-800 font-bold cursor-pointer"
                                            >
                                                <Unlock className="w-3 h-3" /> Mở khóa
                                            </button>
                                        )}
                                        <button
                                            type="button"
                                            onClick={() => handleUpdate(u, { isActive: !u.isActive })}
                                            className="px-2.5 py-1 rounded-lg border border-gray-200 hover:bg-gray-100 font-bold text-gray-700 cursor-pointer"
                                        >
                                            {u.isActive ? 'Khóa TK' : 'Kích hoạt'}
                                        </button>
                                    </td>
                                </tr>
                            );
                        })}
                    </tbody>
                </table>
            </div>
        </div>
    );
}
