package com.fraudengine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Starts the fraud rule engine and enables Spring Boot component discovery. */
@SpringBootApplication
public class FraudRuleEngineApplication {
  public static void main(String[] args) {
    SpringApplication.run(FraudRuleEngineApplication.class, args);
  }
}
