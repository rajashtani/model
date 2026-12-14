package com.bank.issuerservices.authz;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;

/**
 * Runtime Authorization &amp; Fine-Grained Context Service entry point.
 */
@SpringBootApplication
@EnableCaching
@ConfigurationPropertiesScan
public class AuthzServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthzServiceApplication.class, args);
    }
}
