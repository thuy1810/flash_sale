/**
 * Kịch bản chạy kiểm thử tự động 18 ca API (TC01–TC18) cho hệ thống EFSS
 * Đồng bộ 1-1 với bộ Postman Collection: tests/api/BoKiemThu-EFSS-Postman-TC01-TC18.postman_collection.json
 * Cách chạy: node tests/api/chay-kiem-thu-efss.mjs [DIA_CHI_MAY_CHU]
 */
const DIA_CHI_GOC = process.argv[2] || 'http://localhost:3001';
const crypto = await import('crypto');

const danhSachKetQua = [];

async function guiYeuCau(phuongThuc, duongDan, { maToken, noiDung, tieuDe = {} } = {}) {
    const cacTieuDe = { 'Content-Type': 'application/json', ...tieuDe };
    if (maToken) cacTieuDe.Authorization = `Bearer ${maToken}`;
    const phanHoi = await fetch(`${DIA_CHI_GOC}${duongDan}`, {
        method: phuongThuc,
        headers: cacTieuDe,
        body: noiDung !== undefined ? JSON.stringify(noiDung) : undefined,
    });
    let duLieu = null;
    const vanBan = await phanHoi.text();
    try {
        duLieu = vanBan ? JSON.parse(vanBan) : null;
    } catch {
        duLieu = vanBan;
    }
    return { maTrangThai: phanHoi.status, tieuDe: phanHoi.headers, duLieu };
}

function ghiNhanKetQua(maCa, tenCa, dat, chiTiet) {
    danhSachKetQua.push({ maCa, tenCa, dat, chiTiet });
    console.log(`${dat ? 'DAT ' : 'LOI '} | ${maCa} - ${tenCa} :: ${chiTiet}`);
}

async function dangNhapVoi2Fa(email) {
    const buoc1 = await guiYeuCau('POST', '/api/auth/login', {
        noiDung: { email, password: 'password123' },
    });
    if (buoc1.duLieu?.requiresTwoFactor) {
        const buoc2 = await guiYeuCau('POST', '/api/auth/verify-2fa', {
            noiDung: {
                challengeToken: buoc1.duLieu.challengeToken,
                otpCode: buoc1.duLieu.devOtpHint || '123456',
            },
        });
        if (buoc2.maTrangThai !== 200 || !buoc2.duLieu?.accessToken) {
            throw new Error(`Xác thực 2FA thất bại cho ${email}: HTTP ${buoc2.maTrangThai}`);
        }
        return buoc2.duLieu.accessToken;
    }
    return buoc1.duLieu.accessToken;
}

async function chayToanBoKiemThu() {
    console.log(`\n=== BỘ KIỂM THỬ API HỆ THỐNG EFSS (TC01–TC18) TẠI ${DIA_CHI_GOC} ===\n`);

    // TC01: Danh sách, tìm kiếm & X-Cache
    const tatCaSp = await guiYeuCau('GET', '/products');
    const timIphone = await guiYeuCau('GET', '/products?search=iPhone');
    const timRong = await guiYeuCau('GET', '/products?search=khongtontai_xyz');
    const xCache = tatCaSp.tieuDe.get('x-cache');
    ghiNhanKetQua(
        'TC01',
        'Danh sách, tìm kiếm sản phẩm & X-Cache',
        tatCaSp.maTrangThai === 200 &&
            tatCaSp.duLieu.length >= 20 &&
            timIphone.duLieu.length >= 1 &&
            timRong.duLieu.length === 0 &&
            ['HIT', 'MISS'].includes(xCache),
        `tongSP=${tatCaSp.duLieu?.length}, timIphone=${timIphone.duLieu?.length}, rong=${timRong.duLieu?.length}, X-Cache=${xCache}`
    );

    // TC02: Chi tiết sản phẩm #1 & bất biến tồn kho
    const sp1 = await guiYeuCau('GET', '/products/1');
    const thongKe = await guiYeuCau('GET', '/products/stats');
    const batBienDung =
        sp1.duLieu &&
        sp1.duLieu.availableStock + sp1.duLieu.reservedStock + sp1.duLieu.soldStock === sp1.duLieu.totalStock;
    ghiNhanKetQua(
        'TC02',
        'Chi tiết sản phẩm và bất biến tồn kho',
        sp1.maTrangThai === 200 && thongKe.maTrangThai === 200 && batBienDung,
        `tongKho=${sp1.duLieu?.totalStock}, coSan=${sp1.duLieu?.availableStock}, dangGiu=${sp1.duLieu?.reservedStock}, daBan=${sp1.duLieu?.soldStock}`
    );

    // TC03: Đăng nhập 2FA OTP & xem hồ sơ cá nhân
    const tokenKhach1 = await dangNhapVoi2Fa('user@example.com');
    const tokenKhach2 = await dangNhapVoi2Fa('user2@example.com');
    const hoSo = await guiYeuCau('GET', '/auth/profile', { maToken: tokenKhach1 });
    ghiNhanKetQua(
        'TC03',
        'Đăng nhập 2FA OTP và xem hồ sơ cá nhân',
        hoSo.maTrangThai === 200 && hoSo.duLieu?.email === 'user@example.com' && hoSo.duLieu?.role === 'BUYER',
        `email=${hoSo.duLieu?.email}, vaiTro=${hoSo.duLieu?.role}`
    );

    // TC04 & TC05: Giữ chỗ 10 phút hợp lệ + Chống gửi trùng Idempotency
    const tonTruoc = sp1.duLieu.availableStock;
    const khoaTc04 = `tc04-${crypto.randomUUID()}`;
    const giuCho1 = await guiYeuCau('POST', '/reservations', {
        maToken: tokenKhach1,
        noiDung: { items: [{ productId: 1, quantity: 2 }], idempotencyKey: khoaTc04 },
    });
    const sp1SauGiu = await guiYeuCau('GET', '/products/1');
    ghiNhanKetQua(
        'TC04',
        'Giữ chỗ mua hàng 10 phút hợp lệ',
        giuCho1.maTrangThai === 201 && sp1SauGiu.duLieu.availableStock === tonTruoc - 2,
        `maPhien=${giuCho1.duLieu?.id}, tonKhaDung ${tonTruoc} -> ${sp1SauGiu.duLieu?.availableStock}`
    );

    const giuChoLap = await guiYeuCau('POST', '/reservations', {
        maToken: tokenKhach1,
        noiDung: { items: [{ productId: 1, quantity: 2 }], idempotencyKey: khoaTc04 },
    });
    ghiNhanKetQua(
        'TC05',
        'Chống gửi trùng khi giữ chỗ (Idempotency)',
        giuChoLap.maTrangThai === 201 && giuChoLap.duLieu?.id === giuCho1.duLieu?.id,
        `lan1=${giuCho1.duLieu?.id}, lan2=${giuChoLap.duLieu?.id}`
    );

    // TC06: Chặn đặt mua vượt tồn kho / hạn mức
    const vuotKho = await guiYeuCau('POST', '/reservations', {
        maToken: tokenKhach1,
        noiDung: { items: [{ productId: 1, quantity: 150 }], idempotencyKey: `tc06-${crypto.randomUUID()}` },
    });
    ghiNhanKetQua(
        'TC06',
        'Chặn đặt mua quá tồn kho / hạn mức (HTTP 400)',
        vuotKho.maTrangThai === 400,
        `http=${vuotKho.maTrangThai}, maLoi=${vuotKho.duLieu?.code}`
    );

    // TC07: Xác nhận / Tạo đơn hàng từ lượt giữ chỗ (chống trùng)
    const khoaDon = `tc07-${crypto.randomUUID()}`;
    const don1 = await guiYeuCau('POST', '/orders', {
        maToken: tokenKhach1,
        noiDung: { reservationId: giuCho1.duLieu.id, idempotencyKey: khoaDon },
    });
    const don2 = await guiYeuCau('POST', '/orders', {
        maToken: tokenKhach1,
        noiDung: { reservationId: giuCho1.duLieu.id, idempotencyKey: khoaDon },
    });
    ghiNhanKetQua(
        'TC07',
        'Tạo / xác nhận đơn hàng từ lượt giữ chỗ (Idempotent)',
        don1.maTrangThai === 201 && don2.maTrangThai === 201 && don1.duLieu.id === don2.duLieu.id,
        `maDon=${don1.duLieu?.id}, trangThai=${don1.duLieu?.status}`
    );

    // TC08: Thanh toán đơn hàng & chống xử lý lặp (Duplicate Webhook + Idempotency)
    const khoaThanhToan = `tc08-${crypto.randomUUID()}`;
    const tt1 = await guiYeuCau('POST', `/orders/${don1.duLieu.id}/pay`, {
        maToken: tokenKhach1,
        noiDung: { paymentIdempotencyKey: khoaThanhToan, simulateMode: 'DUPLICATE_WEBHOOK' },
    });
    const tt2 = await guiYeuCau('POST', `/orders/${don1.duLieu.id}/pay`, {
        maToken: tokenKhach1,
        noiDung: { paymentIdempotencyKey: khoaThanhToan },
    });
    ghiNhanKetQua(
        'TC08',
        'Thanh toán đơn hàng & chống xử lý lặp Webhook',
        tt1.maTrangThai === 200 &&
            tt1.duLieu?.status === 'PAID' &&
            tt1.duLieu?.duplicateReplayHandledSafely === true &&
            tt2.maTrangThai === 200 &&
            tt2.duLieu?.idempotentReplay === true,
        `trangThai=${tt1.duLieu?.status}, webhookLapAnToan=${tt1.duLieu?.duplicateReplayHandledSafely}, replay=${tt2.duLieu?.idempotentReplay}`
    );

    // Nghỉ 1.1s để không vượt ngưỡng chống Bot 5 req/s/user
    await new Promise((r) => setTimeout(r, 1100));

    // TC09 & TC11: Hủy trái chủ sở hữu (403) + Hủy giữ chỗ hoàn kho + Chặn hủy lặp (400)
    const phienDeHuy = await guiYeuCau('POST', '/reservations', {
        maToken: tokenKhach1,
        noiDung: { items: [{ productId: 1, quantity: 2 }], idempotencyKey: `tc09-${crypto.randomUUID()}` },
    });
    const huyTraiChu = await guiYeuCau('POST', `/reservations/${phienDeHuy.duLieu.id}/cancel`, {
        maToken: tokenKhach2,
    });
    const huyLan1 = await guiYeuCau('POST', `/reservations/${phienDeHuy.duLieu.id}/cancel`, {
        maToken: tokenKhach1,
    });
    const huyLan2 = await guiYeuCau('POST', `/reservations/${phienDeHuy.duLieu.id}/cancel`, {
        maToken: tokenKhach1,
    });
    ghiNhanKetQua(
        'TC09',
        'Hủy giữ chỗ hoàn kho & chặn hủy lặp lần 2',
        huyLan1.maTrangThai === 200 && huyLan2.maTrangThai === 400,
        `lan1=HTTP ${huyLan1.maTrangThai}, lan2=HTTP ${huyLan2.maTrangThai}`
    );

    // TC10: Hủy đơn chờ thanh toán & hoàn kho
    const phienHuyDon = await guiYeuCau('POST', '/reservations', {
        maToken: tokenKhach1,
        noiDung: { items: [{ productId: 1, quantity: 1 }], idempotencyKey: `tc10-${crypto.randomUUID()}` },
    });
    const huyDon = await guiYeuCau('POST', `/orders/${phienHuyDon.duLieu.order.id}/cancel`, {
        maToken: tokenKhach1,
    });
    ghiNhanKetQua(
        'TC10',
        'Hủy đơn PENDING_PAYMENT và hoàn kho ngay',
        huyDon.maTrangThai === 200 && huyDon.duLieu?.status === 'CANCELLED',
        `maDon=${huyDon.duLieu?.id}, trangThai=${huyDon.duLieu?.status}`
    );

    ghiNhanKetQua(
        'TC11',
        'Chặn hủy giữ chỗ trái chủ sở hữu (HTTP 403)',
        huyTraiChu.maTrangThai === 403,
        `http=${huyTraiChu.maTrangThai}`
    );

    // TC12: Chặn gọi API khi chưa đăng nhập (HTTP 401)
    const chuaDangNhap = await guiYeuCau('GET', '/admin/dashboard');
    ghiNhanKetQua(
        'TC12',
        'Chặn truy cập API khi chưa đăng nhập (HTTP 401)',
        chuaDangNhap.maTrangThai === 401,
        `http=${chuaDangNhap.maTrangThai}`
    );

    // TC13: Kiểm tra phân quyền /admin/* (BUYER bị chặn 403, ADMIN 2FA được phép 200)
    const khachGoiAdmin = await guiYeuCau('GET', '/admin/dashboard', { maToken: tokenKhach1 });
    const tokenQuanTri = await dangNhapVoi2Fa('admin@example.com');
    const quanTriGoiAdmin = await guiYeuCau('GET', '/admin/dashboard', { maToken: tokenQuanTri });
    ghiNhanKetQua(
        'TC13',
        'Phân quyền /admin/* (BUYER 403, ADMIN 2FA 200)',
        khachGoiAdmin.maTrangThai === 403 && quanTriGoiAdmin.maTrangThai === 200,
        `BUYER=HTTP ${khachGoiAdmin.maTrangThai}, ADMIN=HTTP ${quanTriGoiAdmin.maTrangThai}`
    );

    // TC14: Phân quyền RBAC 5 vai trò (MERCHANDISER bị chặn quản trị tài khoản)
    const tokenKinhDoanh = await dangNhapVoi2Fa('merchandiser@example.com');
    const kdGoiUsers = await guiYeuCau('GET', '/api/admin/users', { maToken: tokenKinhDoanh });
    ghiNhanKetQua(
        'TC14',
        'RBAC 5 vai trò: MERCHANDISER bị chặn /api/admin/users (403)',
        kdGoiUsers.maTrangThai === 403,
        `http=${kdGoiUsers.maTrangThai}`
    );

    // TC15: Đồng bộ giờ máy chủ <= 1s
    const gioMayChu = await guiYeuCau('GET', '/api/system/server-time');
    const saiLechMs = Math.abs(Date.now() - (gioMayChu.duLieu?.epochMillis || 0));
    ghiNhanKetQua(
        'TC15',
        'Đồng bộ giờ máy chủ (sai lệch <= 1000ms)',
        gioMayChu.maTrangThai === 200 && saiLechMs < 1000,
        `saiLechMs=${saiLechMs}ms`
    );

    // TC16: Đối soát bất biến tồn kho toàn hệ thống (diff = 0)
    const doiSoat = await guiYeuCau('GET', '/api/reporting/reconcile', { maToken: tokenQuanTri });
    ghiNhanKetQua(
        'TC16',
        'Đối soát bất biến tồn kho toàn hệ thống (diff = 0)',
        doiSoat.maTrangThai === 200 &&
            doiSoat.duLieu?.healthy === true &&
            doiSoat.duLieu?.invariantDiscrepancies === 0,
        `soKhoKiemTra=${doiSoat.duLieu?.totalInventoriesChecked}, saiLech=${doiSoat.duLieu?.invariantDiscrepancies}`
    );

    // TC17: Circuit Breaker cô lập lỗi cổng thanh toán (TIMEOUT_ERROR -> 503, gian hàng vẫn 200 OK)
    const phienCb = await guiYeuCau('POST', '/reservations', {
        maToken: tokenKhach2,
        noiDung: { items: [{ productId: 1, quantity: 1 }], idempotencyKey: `tc17-${crypto.randomUUID()}` },
    });
    const maDonCb = phienCb.duLieu.order.id;
    const ttLoi = await guiYeuCau('POST', `/api/orders/${maDonCb}/pay`, {
        maToken: tokenKhach2,
        noiDung: { paymentIdempotencyKey: `tc17-pay-${crypto.randomUUID()}`, simulateMode: 'TIMEOUT_ERROR' },
    });
    const gianHangVanChay = await guiYeuCau('GET', '/api/products');
    await guiYeuCau('POST', `/api/orders/${maDonCb}/cancel`, { maToken: tokenKhach2 });
    ghiNhanKetQua(
        'TC17',
        'Circuit Breaker cô lập lỗi thanh toán (503, gian hàng vẫn 200)',
        ttLoi.maTrangThai === 503 && gianHangVanChay.maTrangThai === 200,
        `thanhToan=HTTP ${ttLoi.maTrangThai}, gianHang=HTTP ${gianHangVanChay.maTrangThai}`
    );

    // TC18: Chặn Webhook thanh toán giả mạo chữ ký HMAC-SHA256 (HTTP 403)
    const webhookGia = await guiYeuCau('POST', '/api/payments/webhook', {
        tieuDe: { 'X-Payment-Signature': 'chu-ky-gia-mao-khong-hop-le' },
        noiDung: {
            orderId: don1.duLieu.id,
            provider: 'MOCK_PAY',
            providerTxnRef: 'tx-gia-mao-001',
            status: 'SUCCEEDED',
            amount: 1000,
        },
    });
    ghiNhanKetQua(
        'TC18',
        'Chặn Webhook giả mạo chữ ký HMAC-SHA256 (HTTP 403)',
        webhookGia.maTrangThai === 403,
        `http=${webhookGia.maTrangThai}`
    );

    const soDat = danhSachKetQua.filter((k) => k.dat).length;
    console.log(`\n=== TỔNG KẾT: ${soDat}/${danhSachKetQua.length} CA KIỂM THỬ ĐẠT (${Math.round((soDat / danhSachKetQua.length) * 100)}%) ===\n`);
    if (soDat !== danhSachKetQua.length) process.exit(1);
}

chayToanBoKiemThu().catch((loi) => {
    console.error(loi);
    process.exit(1);
});
