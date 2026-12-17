package com.playsync;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PlaySyncApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlaySyncApplication.class, args);
    }
}
