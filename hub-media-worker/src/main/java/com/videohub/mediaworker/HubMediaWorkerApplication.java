package com.videohub.mediaworker;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.videohub.mediaworker.mapper")
public class HubMediaWorkerApplication {

    public static void main(String[] args) {
        SpringApplication.run(HubMediaWorkerApplication.class, args);
    }
}
