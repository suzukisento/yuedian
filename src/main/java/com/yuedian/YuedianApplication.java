package com.yuedian;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@MapperScan("com.yuedian.mapper")
@SpringBootApplication
public class YuedianApplication {

    public static void main(String[] args) {
        SpringApplication.run(YuedianApplication.class, args);
    }
}
