package com.fraudengine.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Supplies the application clock used to timestamp assessments and rule changes. */
@Configuration
public class TimeConfiguration {
  // Injecting Clock lets tests use fixed time instead of depending on the system clock.
  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
