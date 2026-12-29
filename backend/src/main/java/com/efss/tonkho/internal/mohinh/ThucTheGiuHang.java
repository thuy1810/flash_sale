package com.efss.tonkho.internal.mohinh;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Thực thể lưu trữ phiên giữ hàng tạm thời (TTL 10 phút) của người mua trong bảng inventory_holds.
 */
@Entity
@Table(name = "inventory_holds")
public class ThucTheGiuHang {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maPhienGiu;

    @Column(name = "campaign_item_id", nullable = false)
    private Long maMucChienDich;

    @Column(name = "user_id", nullable = false)
    private Long maNguoiDung;

    @Column(name = "purchase_request_id", nullable = false)
    private Long maYeuCauMua;

    @Column(name = "order_id")
    private Long maDonHang;

    @Column(name = "quantity", nullable = false)
    private int soLuong;

    @Column(name = "status", nullable = false, length = 32)
    private String trangThai = "ACTIVE";

    @Column(name = "expires_at", nullable = false)
    private Instant hetHanLuc;

    @Column(name = "released_at")
    private Instant giaiPhongLuc;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    public Long layMaPhienGiu() { return maPhienGiu; }
    public Long layMaMucChienDich() { return maMucChienDich; }
    public void datMaMucChienDich(Long maMucChienDich) { this.maMucChienDich = maMucChienDich; }
    public Long layMaNguoiDung() { return maNguoiDung; }
    public void datMaNguoiDung(Long maNguoiDung) { this.maNguoiDung = maNguoiDung; }
    public Long layMaYeuCauMua() { return maYeuCauMua; }
    public void datMaYeuCauMua(Long maYeuCauMua) { this.maYeuCauMua = maYeuCauMua; }
    public Long layMaDonHang() { return maDonHang; }
    public void datMaDonHang(Long maDonHang) { this.maDonHang = maDonHang; }
    public int laySoLuong() { return soLuong; }
    public void datSoLuong(int soLuong) { this.soLuong = soLuong; }
    public String layTrangThai() { return trangThai; }
    public void datTrangThai(String trangThai) { this.trangThai = trangThai; }
    public Instant layHetHanLuc() { return hetHanLuc; }
    public void datHetHanLuc(Instant hetHanLuc) { this.hetHanLuc = hetHanLuc; }
    public Instant layGiaiPhongLuc() { return giaiPhongLuc; }
    public void datGiaiPhongLuc(Instant giaiPhongLuc) { this.giaiPhongLuc = giaiPhongLuc; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
}
