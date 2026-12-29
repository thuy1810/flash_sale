package com.efss;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.modulith.Modulith;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Điểm khởi chạy chính của ứng dụng Backend EFSS (Hệ thống Thương mại Điện tử Flash Sale).
 * Tổ chức theo kiến trúc Modular Monolith (Spring Modulith) với 8 mô-đun nghiệp vụ và tầng dùng chung.
 */
@Modulith(systemName = "Hệ thống Thương mại Điện tử Flash Sale (EFSS)")
@SpringBootApplication
@EnableScheduling
@EnableAsync
public class UngDungEfss {
    public static void main(String[] thamSo) {
        SpringApplication.run(UngDungEfss.class, thamSo);
    }
}
