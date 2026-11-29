package com.example.fraud.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
  @Bean
  OpenAPI fraudOpenApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("Fraud Rule Engine API")
                .version("v1")
                .description(
                    "Evaluates categorized transaction events and retains a decision-level audit trail."));
  }
}
