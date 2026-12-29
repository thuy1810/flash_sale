package com.efss.donhang.internal.kholuutru;

import com.efss.donhang.internal.mohinh.ThucTheDongDonHang;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/**
 * Kho lưu trữ truy vấn các dòng mặt hàng chi tiết của đơn hàng (order_items).
 */
public interface KhoLuuTruDongDonHang extends JpaRepository<ThucTheDongDonHang, Long> {
    List<ThucTheDongDonHang> findByMaDonHang(Long maDonHang);
    List<ThucTheDongDonHang> findByMaDonHangIn(Collection<Long> danhSachMaDonHang);
}
