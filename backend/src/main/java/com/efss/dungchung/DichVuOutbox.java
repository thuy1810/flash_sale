package com.efss.dungchung;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Dịch vụ Transactional Outbox + Tác vụ chuyển tiếp định kỳ + DLQ.
 * Đảm bảo sự kiện thời gian thực WebSocket và RabbitMQ không bị thất lạc khi ghi nhận giao dịch.
 */
@Service
public class DichVuOutbox {
    private static final Logger nhatKy = LoggerFactory.getLogger(DichVuOutbox.class);
    private static final int SO_LAN_THU_LAI_TOI_DA = 3;

    private final KhoLuuTruTinNhanOutbox khoLuuTru;
    private final ObjectMapper boChuyenDoiJson;
    private final BoPhatSuKienThoiGianThuc boPhatSuKien;
    private final DichVuBoDem dichVuBoDem;
    private final DichVuKhoaPhanTan dichVuKhoa;
    private final RabbitTemplate mauRabbit;
    private final boolean batRabbit;

    public DichVuOutbox(
            KhoLuuTruTinNhanOutbox khoLuuTru,
            ObjectMapper boChuyenDoiJson,
            BoPhatSuKienThoiGianThuc boPhatSuKien,
            DichVuBoDem dichVuBoDem,
            DichVuKhoaPhanTan dichVuKhoa,
            ObjectProvider<RabbitTemplate> boCungCapRabbit,
            @Value("${efss.rabbitmq.enabled:false}") boolean batRabbit
    ) {
        this.khoLuuTru = khoLuuTru;
        this.boChuyenDoiJson = boChuyenDoiJson;
        this.boPhatSuKien = boPhatSuKien;
        this.dichVuBoDem = dichVuBoDem;
        this.dichVuKhoa = dichVuKhoa;
        this.mauRabbit = boCungCapRabbit.getIfAvailable();
        this.batRabbit = batRabbit;
    }

    /** Ghi sự kiện vào bảng outbox trong cùng giao dịch ACID với nghiệp vụ chính. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void duaVaoHangDoi(String loaiThucThe, String maThucThe, String loaiSuKien, Map<String, Object> duLieu) {
        try {
            ThucTheTinNhanOutbox tinNhan = new ThucTheTinNhanOutbox();
            tinNhan.datLoaiThucThe(loaiThucThe);
            tinNhan.datMaThucThe(maThucThe);
            tinNhan.datLoaiSuKien(loaiSuKien);
            tinNhan.datNoiDungJson(boChuyenDoiJson.writeValueAsString(duLieu));
            tinNhan.datTrangThai("PENDING");
            tinNhan.datThoiDiemTao(Instant.now());
            khoLuuTru.save(tinNhan);
        } catch (Exception ngoaiLe) {
            throw new IllegalStateException("Không thể tuần tự hóa dữ liệu Outbox", ngoaiLe);
        }
    }

    @Scheduled(fixedDelay = 1000)
    public void chuyenTiepTinNhanCho() {
        dichVuKhoa.thucThiVoiKhoa("worker:outbox-relay", Duration.ofSeconds(5), this::xuLyLoTinNhan);
    }

    public void xuLyLoTinNhan() {
        List<ThucTheTinNhanOutbox> loTinNhan = khoLuuTru.findByTrangThaiInOrderByThoiDiemTaoAsc(
                List.of("PENDING", "FAILED"), PageRequest.of(0, 50));
        if (loTinNhan.isEmpty()) return;

        for (ThucTheTinNhanOutbox tinNhan : loTinNhan) {
            try {
                Map<String, Object> duLieu = boChuyenDoiJson.readValue(tinNhan.layNoiDungJson(), new TypeReference<>() {});
                // 1. Phát sự kiện thời gian thực qua WebSocket
                boPhatSuKien.phatSuKien(tinNhan.layLoaiSuKien(), duLieu);

                // 2. Đẩy sự kiện lên RabbitMQ nếu được kích hoạt
                if (batRabbit && mauRabbit != null) {
                    mauRabbit.convertAndSend(CauHinhRabbitMq.TRAO_DOI_SU_KIEN_EFSS, "outbox." + tinNhan.layLoaiSuKien(), tinNhan.layNoiDungJson());
                }

                tinNhan.datTrangThai("PUBLISHED");
                tinNhan.datThoiDiemXuLy(Instant.now());
                tinNhan.datLoiGanNhat(null);
            } catch (Exception ngoaiLe) {
                int lanThuTiepTheo = tinNhan.laySoLanThuLai() + 1;
                tinNhan.datSoLanThuLai(lanThuTiepTheo);
                tinNhan.datLoiGanNhat(ngoaiLe.getMessage());
                if (lanThuTiepTheo >= SO_LAN_THU_LAI_TOI_DA) {
                    tinNhan.datTrangThai("DLQ");
                    nhatKy.error("Tin nhắn Outbox #{} chuyển sang DLQ sau {} lần thử: {}", tinNhan.layMaTinNhan(), lanThuTiepTheo, ngoaiLe.getMessage());
                } else {
                    tinNhan.datTrangThai("FAILED");
                }
            }
            khoLuuTru.save(tinNhan);
        }
    }

    public Map<String, Object> layThongKe() {
        return Map.of(
                "pending", khoLuuTru.countByTrangThai("PENDING"),
                "published", khoLuuTru.countByTrangThai("PUBLISHED"),
                "failed", khoLuuTru.countByTrangThai("FAILED"),
                "dlq", khoLuuTru.countByTrangThai("DLQ"),
                "rabbitEnabled", batRabbit
        );
    }
}
