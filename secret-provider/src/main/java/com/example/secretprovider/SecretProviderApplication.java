package com.example.secretprovider;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@SpringBootApplication
@EnableScheduling
public class SecretProviderApplication {

    public static void main(String[] args) {
        SpringApplication.run(SecretProviderApplication.class, args);
    }

    /** Time source for secret expiry (replaceable in tests). */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
