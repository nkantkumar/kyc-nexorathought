package com.bank.kyc.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.bank.kyc")
@EntityScan(basePackages = "com.bank.kyc.infrastructure.entity")
@EnableJpaRepositories(basePackages = "com.bank.kyc.infrastructure.repository")
@EnableScheduling
public class KycApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(KycApiApplication.class, args);
    }
}
