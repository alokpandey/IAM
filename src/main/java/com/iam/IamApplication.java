package com.iam;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main entry point for the IAM (Identity and Access Management) application.
 *
 * This Spring Boot application provides identity and access management services
 * including user authentication, authorization, and role-based access control.
 */
@SpringBootApplication
public class IamApplication {

    public static void main(String[] args) {
        SpringApplication.run(IamApplication.class, args);
    }
}

