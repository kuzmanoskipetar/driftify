package com.driftify;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DriftifyApplication {

    public static void main(String[] args) {
        SpringApplication.run(DriftifyApplication.class, args);
    }

}
