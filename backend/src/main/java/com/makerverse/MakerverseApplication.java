package com.makerverse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MakerverseApplication {
    public static void main(String[] args) {
        SpringApplication.run(MakerverseApplication.class, args);
    }
}
