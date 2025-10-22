package com.example.photosystem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main Spring Boot application class for Photo Upload Download System
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
public class PhotoSystemApplication {

    public static void main(String[] args) {
        SpringApplication.run(PhotoSystemApplication.class, args);
    }
}