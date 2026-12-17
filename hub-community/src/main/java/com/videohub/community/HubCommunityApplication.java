package com.videohub.community;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.videohub.community.mapper")
public class HubCommunityApplication {

    public static void main(String[] args) {
        SpringApplication.run(HubCommunityApplication.class, args);
    }
}
