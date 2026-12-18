package com.greatbidder.ipl;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GreatBidderApplication {
    public static void main(String[] args) {
        SpringApplication.run(GreatBidderApplication.class, args);
    }
}

