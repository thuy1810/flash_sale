package com.efss.tonkho.internal.mohinh;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Thực thể lưu trữ tồn kho phân bổ cho từng mặt hàng trong chiến dịch Flash Sale (bảng campaign_inventories).
 * Bảo toàn bất biến: tonKhaDung + dangGiu + daBan = soLuongPhanBo.
 */
@Entity
@Table(name = "campaign_inventories")
public class ThucTheTonKhoChienDich {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maTonKho;

    @Column(name = "campaign_item_id", nullable = false, unique = true)
    private Long maMucChienDich;

    @Column(name = "allocated_qty", nullable = false)
    private int soLuongPhanBo;

    @Column(name = "remaining_qty", nullable = false)
    private int tonKhaDung;

    @Column(name = "held_qty", nullable = false)
    private int dangGiu = 0;

    @Column(name = "sold_qty", nullable = false)
    private int daBan = 0;

    @Version
    @Column(name = "version", nullable = false)
    private long phienBan = 0L;

    @Column(name = "updated_at", nullable = false)
    private Instant thoiDiemCapNhat = Instant.now();

    public Long layMaTonKho() { return maTonKho; }
    public Long layMaMucChienDich() { return maMucChienDich; }
    public void datMaMucChienDich(Long maMucChienDich) { this.maMucChienDich = maMucChienDich; }
    public int laySoLuongPhanBo() { return soLuongPhanBo; }
    public void datSoLuongPhanBo(int soLuongPhanBo) { this.soLuongPhanBo = soLuongPhanBo; }
    public int layTonKhaDung() { return tonKhaDung; }
    public void datTonKhaDung(int tonKhaDung) { this.tonKhaDung = tonKhaDung; }
    public int layDangGiu() { return dangGiu; }
    public void datDangGiu(int dangGiu) { this.dangGiu = dangGiu; }
    public int layDaBan() { return daBan; }
    public void datDaBan(int daBan) { this.daBan = daBan; }
    public long layPhienBan() { return phienBan; }
    public void datPhienBan(long phienBan) { this.phienBan = phienBan; }
    public Instant layThoiDiemCapNhat() { return thoiDiemCapNhat; }
    public void datThoiDiemCapNhat(Instant thoiDiemCapNhat) { this.thoiDiemCapNhat = thoiDiemCapNhat; }
}
