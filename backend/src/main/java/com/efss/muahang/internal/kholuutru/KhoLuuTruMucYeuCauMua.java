package com.efss.muahang.internal.kholuutru;

import com.efss.muahang.internal.mohinh.ThucTheMucYeuCauMua;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Kho lưu trữ JPA cho chi tiết các mặt hàng thuộc yêu cầu đặt mua.
 */
public interface KhoLuuTruMucYeuCauMua extends JpaRepository<ThucTheMucYeuCauMua, Long> {
    List<ThucTheMucYeuCauMua> findByMaYeuCauMua(Long maYeuCauMua);
}
