package com.videohub.analytics;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.videohub.analytics.mapper")
public class HubAnalyticsApplication {

    public static void main(String[] args) {
        SpringApplication.run(HubAnalyticsApplication.class, args);
    }
}
