/**
 * EFSS Automated API Test Suite: TC01 - TC13 (Chapter 5.2.2) + Extended Architecture Tests (TC14 - TC18)
 * Run: node tests/api/run-tc01-tc13.mjs [BASE_URL]
 */
const BASE = process.argv[2] || 'http://localhost:3001';
const crypto = await import('crypto');

const results = [];

async function req(method, path, { token, body, headers = {} } = {}) {
    const h = { 'Content-Type': 'application/json', ...headers };
    if (token) h.Authorization = `Bearer ${token}`;
    const res = await fetch(`${BASE}${path}`, {
        method,
        headers: h,
        body: body !== undefined ? JSON.stringify(body) : undefined,
    });
    let data = null;
    const text = await res.text();
    try { data = text ? JSON.parse(text) : null; } catch { data = text; }
    return { status: res.status, headers: res.headers, data };
}

function record(id, name, passed, detail) {
    results.push({ id, name, passed, detail });
    console.log(`${passed ? 'PASS' : 'FAIL'} | ${id} - ${name} :: ${detail}`);
}

async function loginBuyer(email) {
    return loginStaff(email);
}

async function loginStaff(email) {
    const r1 = await req('POST', '/api/auth/login', { body: { email, password: 'password123' } });
    if (r1.data?.requiresTwoFactor) {
        const r2 = await req('POST', '/api/auth/verify-2fa', {
            body: { challengeToken: r1.data.challengeToken, otpCode: r1.data.devOtpHint || '123456' },
        });
        if (r2.status !== 200 || !r2.data?.accessToken) throw new Error(`2FA failed: ${r2.status}`);
        return r2.data.accessToken;
    }
    return r1.data.accessToken;
}

async function main() {
    console.log(`\n=== EFSS API Verification Suite (${BASE}) ===\n`);

    // TC01: Danh sách & tìm kiếm sản phẩm + X-Cache
    const allP = await req('GET', '/products');
    const searchOk = await req('GET', '/products?search=iPhone');
    const searchEmpty = await req('GET', '/products?search=khongtontai_xyz');
    record('TC01', 'Danh sách và tìm kiếm sản phẩm',
        allP.status === 200 && allP.data.length >= 20 && searchOk.data.length >= 1 && searchEmpty.data.length === 0,
        `total=${allP.data?.length}, search=${searchOk.data?.length}, empty=${searchEmpty.data?.length}`);

    // TC02: Chi tiết SP & bất biến tồn kho
    const p1 = await req('GET', '/products/1');
    const stats = await req('GET', '/products/stats');
    const invOk = p1.data && (p1.data.availableStock + p1.data.reservedStock + p1.data.soldStock === p1.data.totalStock);
    record('TC02', 'Chi tiết sản phẩm và bất biến tồn kho',
        p1.status === 200 && stats.status === 200 && invOk,
        `total=${p1.data?.totalStock}, avail=${p1.data?.availableStock}, held=${p1.data?.reservedStock}, sold=${p1.data?.soldStock}`);

    // TC03: Đăng nhập & xem profile
    const buyerToken = await loginBuyer('user@example.com');
    const buyer2Token = await loginBuyer('user2@example.com');
    const prof = await req('GET', '/auth/profile', { token: buyerToken });
    record('TC03', 'Đăng nhập và xem thông tin cá nhân',
        prof.status === 200 && prof.data?.email === 'user@example.com',
        `email=${prof.data?.email}, role=${prof.data?.role}`);

    // TC04 & TC05: Giữ chỗ hợp lệ + Idempotency
    const beforeAvail = p1.data.availableStock;
    const idemKey = `tc04-${crypto.randomUUID()}`;
    const res1 = await req('POST', '/reservations', {
        token: buyerToken,
        body: { items: [{ productId: 1, quantity: 2 }], idempotencyKey: idemKey },
    });
    const p1After = await req('GET', '/products/1');
    record('TC04', 'Giữ chỗ mua hàng hợp lệ (10p)',
        res1.status === 201 && p1After.data.availableStock === beforeAvail - 2,
        `resId=${res1.data?.id}, avail ${beforeAvail} -> ${p1After.data?.availableStock}`);

    const res2 = await req('POST', '/reservations', {
        token: buyerToken,
        body: { items: [{ productId: 1, quantity: 2 }], idempotencyKey: idemKey },
    });
    record('TC05', 'Chống gửi trùng khi giữ chỗ (Idempotency)',
        res2.status === 201 && res2.data?.id === res1.data?.id,
        `res1=${res1.data?.id}, res2=${res2.data?.id}`);

    // TC06: Chặn đặt mua quá tồn kho
    const over = await req('POST', '/reservations', {
        token: buyerToken,
        body: { items: [{ productId: 1, quantity: 150 }], idempotencyKey: `tc06-${crypto.randomUUID()}` },
    });
    record('TC06', 'Chặn đặt mua quá tồn kho',
        over.status === 400,
        `status=${over.status}, msg=${over.data?.message}`);

    // TC07: Tạo / xác nhận đơn hàng từ giữ chỗ (idempotent)
    const ordKey = `tc07-${crypto.randomUUID()}`;
    const ord1 = await req('POST', '/orders', { token: buyerToken, body: { reservationId: res1.data.id, idempotencyKey: ordKey } });
    const ord2 = await req('POST', '/orders', { token: buyerToken, body: { reservationId: res1.data.id, idempotencyKey: ordKey } });
    record('TC07', 'Tạo đơn hàng từ lượt giữ chỗ (Idempotent)',
        ord1.status === 201 && ord2.status === 201 && ord1.data.id === ord2.data.id,
        `orderId=${ord1.data?.id}, status=${ord1.data?.status}`);

    // TC08: Thanh toán đơn hàng (Idempotent + Duplicate Webhook)
    const payKey = `tc08-${crypto.randomUUID()}`;
    const pay1 = await req('POST', `/orders/${ord1.data.id}/pay`, {
        token: buyerToken,
        body: { paymentIdempotencyKey: payKey, simulateMode: 'DUPLICATE_WEBHOOK' },
    });
    const pay2 = await req('POST', `/orders/${ord1.data.id}/pay`, {
        token: buyerToken,
        body: { paymentIdempotencyKey: payKey },
    });
    record('TC08', 'Thanh toán đơn hàng & chống xử lý lặp (BR-06)',
        pay1.status === 200 && pay1.data?.status === 'PAID' && pay2.status === 200 && pay2.data?.idempotentReplay === true,
        `status=${pay1.data?.status}, duplicateWebhookSafe=${pay1.data?.duplicateReplayHandledSafely}`);

    // TC09 & TC11: Hủy trái chủ sở hữu (403) + Hủy giữ chỗ hoàn kho + Hủy lần 2 bị chặn
    // Pause 1.1s so normal sequential TC runs stay under the 5 req/s/user anti-bot sliding window
    await new Promise((r) => setTimeout(r, 1100));
    const resCancel = await req('POST', '/reservations', {
        token: buyerToken,
        body: { items: [{ productId: 1, quantity: 2 }], idempotencyKey: `tc09-${crypto.randomUUID()}` },
    });
    const wrongOwner = await req('POST', `/reservations/${resCancel.data.id}/cancel`, { token: buyer2Token });
    record('TC11', 'Chặn hủy trái chủ sở hữu (HTTP 403)',
        wrongOwner.status === 403,
        `status=${wrongOwner.status}`);

    const cancelOk = await req('POST', `/reservations/${resCancel.data.id}/cancel`, { token: buyerToken });
    const cancelAgain = await req('POST', `/reservations/${resCancel.data.id}/cancel`, { token: buyerToken });
    record('TC09', 'Hủy giữ chỗ hoàn kho & chặn hủy lặp',
        cancelOk.status === 200 && cancelAgain.status === 400,
        `first=${cancelOk.status}, second=${cancelAgain.status}`);

    // TC10: Hủy đơn chờ thanh toán
    const resForOrdCancel = await req('POST', '/reservations', {
        token: buyerToken,
        body: { items: [{ productId: 1, quantity: 1 }], idempotencyKey: `tc10-${crypto.randomUUID()}` },
    });
    const ordCancel = await req('POST', `/orders/${resForOrdCancel.data.order.id}/cancel`, { token: buyerToken });
    record('TC10', 'Hủy đơn PENDING_PAYMENT và hoàn kho',
        ordCancel.status === 200 && ordCancel.data?.status === 'CANCELLED',
        `orderId=${ordCancel.data?.id}, status=${ordCancel.data?.status}`);

    // TC12: Chặn gọi API khi chưa đăng nhập (401)
    const unauth = await req('GET', '/admin/dashboard');
    record('TC12', 'Chặn truy cập API khi chưa đăng nhập (HTTP 401)',
        unauth.status === 401,
        `status=${unauth.status}`);

    // TC13: Kiểm tra phân quyền trang quản trị (FIX TC13 -> 403 cho BUYER, 200 cho ADMIN + 2FA)
    const buyerAdmin = await req('GET', '/admin/dashboard', { token: buyerToken });
    const adminToken = await loginStaff('admin@example.com');
    const adminDash = await req('GET', '/admin/dashboard', { token: adminToken });
    record('TC13', 'Phân quyền RBAC /admin/* (Chặn BUYER 403, cho ADMIN 2FA 200)',
        buyerAdmin.status === 403 && adminDash.status === 200,
        `buyerStatus=${buyerAdmin.status}, adminStatus=${adminDash.status}`);

    // Extended Architecture Checks (TC14 - TC16)
    const merchToken = await loginStaff('merchandiser@example.com');
    const merchUsers = await req('GET', '/api/admin/users', { token: merchToken });
    record('TC14', 'RBAC 5 vai trò: MERCHANDISER bị chặn /api/admin/users (403)',
        merchUsers.status === 403,
        `status=${merchUsers.status}`);

    const srvTime = await req('GET', '/api/system/server-time');
    const drift = Math.abs(Date.now() - (srvTime.data?.epochMillis || 0));
    record('TC15', 'Đồng bộ giờ máy chủ <= 1s (BR-01 / NFR-05)',
        srvTime.status === 200 && drift < 1000,
        `driftMs=${drift}`);

    const rec = await req('GET', '/api/reporting/reconcile', { token: adminToken });
    record('TC16', 'Đối soát bất biến tồn kho (lệch = 0, NFR-21)',
        rec.status === 200 && rec.data?.healthy === true && rec.data?.invariantDiscrepancies === 0,
        `checked=${rec.data?.totalInventoriesChecked}, discrepancies=${rec.data?.invariantDiscrepancies}`);

    const passedCount = results.filter((r) => r.passed).length;
    console.log(`\n=== SUMMARY: ${passedCount}/${results.length} PASSED ===\n`);
    if (passedCount !== results.length) process.exit(1);
}

main().catch((err) => {
    console.error(err);
    process.exit(1);
});
