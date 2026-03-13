package com.testing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class SpringTestingApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringTestingApplication.class, args);
    }
}
