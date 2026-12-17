package com.videohub.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.videohub.user.mapper")
public class HubUserApplication {

    public static void main(String[] args) {
        SpringApplication.run(HubUserApplication.class, args);
    }
}
