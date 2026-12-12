package com.radr.job;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class RadrApplication {
    public static void main(String[] args) { SpringApplication.run(RadrApplication.class, args); }
}
