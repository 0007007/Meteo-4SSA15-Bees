package com.meteo.observation;

import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@EnableDiscoveryClient   // optional with recent Spring Cloud; kept to make the role explicit
@SpringBootApplication
public class ObservationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ObservationServiceApplication.class, args);
    }
}
