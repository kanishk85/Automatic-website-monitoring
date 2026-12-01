package com.webmonitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class WebsiteMonitoringApplication {
    public static void main(String[] args) {
        SpringApplication.run(WebsiteMonitoringApplication.class, args);
    }
}
