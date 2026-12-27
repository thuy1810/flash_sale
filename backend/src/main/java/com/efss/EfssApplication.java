package com.efss;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.modulith.Modulith;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@Modulith(systemName = "E-commerce Flash Sale System (EFSS)")
@SpringBootApplication
@EnableScheduling
@EnableAsync
public class EfssApplication {
    public static void main(String[] args) {
        SpringApplication.run(EfssApplication.class, args);
    }
}
