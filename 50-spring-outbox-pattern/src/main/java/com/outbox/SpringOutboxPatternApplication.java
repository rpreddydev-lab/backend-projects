package com.outbox;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SpringOutboxPatternApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringOutboxPatternApplication.class, args);
    }
}
