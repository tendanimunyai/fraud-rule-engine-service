package com.example.fraud.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfiguration {
  // Injecting Clock lets tests use fixed time instead of depending on the system clock.
  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
