package com.vaultsecrets;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SpringVaultSecretsApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringVaultSecretsApplication.class, args);
    }
}
