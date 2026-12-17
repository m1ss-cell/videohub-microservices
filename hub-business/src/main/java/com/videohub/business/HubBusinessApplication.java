package com.videohub.business;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.videohub.business.mapper")
public class HubBusinessApplication {

    public static void main(String[] args) {
        SpringApplication.run(HubBusinessApplication.class, args);
    }
}
