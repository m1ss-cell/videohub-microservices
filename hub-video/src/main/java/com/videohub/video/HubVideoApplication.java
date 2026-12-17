package com.videohub.video;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.videohub.video.mapper")
public class HubVideoApplication {

    public static void main(String[] args) {
        SpringApplication.run(HubVideoApplication.class, args);
    }
}
