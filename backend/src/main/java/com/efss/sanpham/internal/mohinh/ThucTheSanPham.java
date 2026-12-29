package com.efss.sanpham.internal.mohinh;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Thực thể lưu trữ thông tin sản phẩm gốc trong bảng products.
 */
@Entity
@Table(name = "products")
public class ThucTheSanPham {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maSanPham;

    @Column(name = "sku_code", nullable = false, unique = true, length = 64)
    private String maSku;

    @Column(name = "product_name", nullable = false)
    private String tenSanPham;

    @Column(name = "category_code", nullable = false, length = 128)
    private String maDanhMuc = "Điện thoại & Tablet";

    @Column(name = "brand", nullable = false, length = 128)
    private String thuongHieu = "Apple";

    @Column(name = "supplier_code", nullable = false, length = 64)
    private String maNhaCungCap = "SUP-DEFAULT";

    @Column(name = "supplier_name", nullable = false)
    private String tenNhaCungCap = "Nhà phân phối chính hãng";

    @Column(name = "original_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal giaGoc;

    @Column(name = "safety_floor_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal giaSanAnToan;

    @Column(name = "master_stock", nullable = false)
    private int tonKhoGoc = 0;

    @Column(name = "image_url", length = 512)
    private String duongDanAnh;

    @Column(name = "description", columnDefinition = "TEXT")
    private String moTa;

    @Column(name = "specs_json", columnDefinition = "TEXT")
    private String chuoiThongSoJson;

    @Column(name = "rating", nullable = false, precision = 3, scale = 1)
    private BigDecimal diemDanhGia = new BigDecimal("4.8");

    @Column(name = "review_count", nullable = false)
    private int soLuotDanhGia = 0;

    @Column(name = "badge", length = 64)
    private String nhanHienThi;

    @Column(name = "is_active", nullable = false)
    private boolean dangKinhDoanh = true;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant thoiDiemCapNhat = Instant.now();

    public Long layMaSanPham() { return maSanPham; }
    public String layMaSku() { return maSku; }
    public void datMaSku(String maSku) { this.maSku = maSku; }
    public String layTenSanPham() { return tenSanPham; }
    public void datTenSanPham(String tenSanPham) { this.tenSanPham = tenSanPham; }
    public String layMaDanhMuc() { return maDanhMuc; }
    public void datMaDanhMuc(String maDanhMuc) { this.maDanhMuc = maDanhMuc; }
    public String layThuongHieu() { return thuongHieu; }
    public void datThuongHieu(String thuongHieu) { this.thuongHieu = thuongHieu; }
    public String layMaNhaCungCap() { return maNhaCungCap; }
    public void datMaNhaCungCap(String maNhaCungCap) { this.maNhaCungCap = maNhaCungCap; }
    public String layTenNhaCungCap() { return tenNhaCungCap; }
    public void datTenNhaCungCap(String tenNhaCungCap) { this.tenNhaCungCap = tenNhaCungCap; }
    public BigDecimal layGiaGoc() { return giaGoc; }
    public void datGiaGoc(BigDecimal giaGoc) { this.giaGoc = giaGoc; }
    public BigDecimal layGiaSanAnToan() { return giaSanAnToan; }
    public void datGiaSanAnToan(BigDecimal giaSanAnToan) { this.giaSanAnToan = giaSanAnToan; }
    public int layTonKhoGoc() { return tonKhoGoc; }
    public void datTonKhoGoc(int tonKhoGoc) { this.tonKhoGoc = tonKhoGoc; }
    public String layDuongDanAnh() { return duongDanAnh; }
    public void datDuongDanAnh(String duongDanAnh) { this.duongDanAnh = duongDanAnh; }
    public String layMoTa() { return moTa; }
    public void datMoTa(String moTa) { this.moTa = moTa; }
    public String layChuoiThongSoJson() { return chuoiThongSoJson; }
    public void datChuoiThongSoJson(String chuoiThongSoJson) { this.chuoiThongSoJson = chuoiThongSoJson; }
    public BigDecimal layDiemDanhGia() { return diemDanhGia; }
    public void datDiemDanhGia(BigDecimal diemDanhGia) { this.diemDanhGia = diemDanhGia; }
    public int laySoLuotDanhGia() { return soLuotDanhGia; }
    public void datSoLuotDanhGia(int soLuotDanhGia) { this.soLuotDanhGia = soLuotDanhGia; }
    public String layNhanHienThi() { return nhanHienThi; }
    public void datNhanHienThi(String nhanHienThi) { this.nhanHienThi = nhanHienThi; }
    public boolean dangKinhDoanh() { return dangKinhDoanh; }
    public void datDangKinhDoanh(boolean dangKinhDoanh) { this.dangKinhDoanh = dangKinhDoanh; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
    public Instant layThoiDiemCapNhat() { return thoiDiemCapNhat; }
    public void datThoiDiemCapNhat(Instant thoiDiemCapNhat) { this.thoiDiemCapNhat = thoiDiemCapNhat; }
}
