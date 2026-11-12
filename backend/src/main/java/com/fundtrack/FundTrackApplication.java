package com.fundtrack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FundTrackApplication {
    public static void main(String[] args) {
        SpringApplication.run(FundTrackApplication.class, args);
    }
}
