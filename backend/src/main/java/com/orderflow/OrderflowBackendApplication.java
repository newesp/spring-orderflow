package com.orderflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OrderflowBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderflowBackendApplication.class, args);
    }
}
