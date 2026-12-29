package com.efss.dungchung;

/**
 * Danh sách 5 vai trò phân quyền (RBAC) trong hệ thống EFSS.
 * Tên hằng số giữ nguyên để khớp ràng buộc CHECK trong bảng users của PostgreSQL.
 */
public enum VaiTro {
    BUYER("Khách hàng"),
    MERCHANDISER("Nhân viên Kinh doanh Flash Sale"),
    SALES_SUPPORT("Nhân viên Hỗ trợ Bán hàng"),
    OPERATIONS("Nhân viên Vận hành Kho & Đơn"),
    ADMIN("Quản trị viên Hệ thống");

    private final String tenHienThi;

    VaiTro(String tenHienThi) {
        this.tenHienThi = tenHienThi;
    }

    public String layTenHienThi() {
        return tenHienThi;
    }

    /** Kiểm tra xem tài khoản có thuộc khối nhân viên nội bộ hay không. */
    public boolean laNhanVien() {
        return this != BUYER;
    }

    /** Chuyển đổi chuỗi vai trò từ yêu cầu hoặc token JWT sang enum VaiTro. */
    public static VaiTro tuChuoi(String giaTri) {
        if (giaTri == null || giaTri.isBlank()) {
            return BUYER;
        }
        String daChuanHoa = giaTri.trim().toUpperCase();
        if ("USER".equals(daChuanHoa)) {
            return BUYER;
        }
        return VaiTro.valueOf(daChuanHoa);
    }
}
