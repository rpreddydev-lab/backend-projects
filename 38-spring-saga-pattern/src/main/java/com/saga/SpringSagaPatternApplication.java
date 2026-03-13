package com.saga;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SpringSagaPatternApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringSagaPatternApplication.class, args);
    }
}
