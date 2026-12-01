package com.fraudengine;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Checks application startup and the default demo configuration. */
@SpringBootTest
@AutoConfigureMockMvc
class FraudRuleEngineApplicationTest {
  @Autowired MockMvc mvc;

  @Test
  void contextLoadsWithLiquibaseManagedSchema() {}

  @Test
  void demo_keys_allow_access_to_rule_and_review_endpoints() throws Exception {
    mvc.perform(
            post("/api/v1/fraud-rules")
                .header("Authorization", "Bearer demo-rule-admin-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            get("/api/v1/transactions/reviews").header("Authorization", "Bearer demo-review-key"))
        .andExpect(status().isOk());
  }

  @Test
  void main_starts_the_application_with_the_supplied_arguments() {
    String[] arguments = {"--server.port=8081", "--spring.profiles.active=test"};
    try (MockedStatic<SpringApplication> spring = Mockito.mockStatic(SpringApplication.class)) {
      FraudRuleEngineApplication.main(arguments);
      spring.verify(() -> SpringApplication.run(FraudRuleEngineApplication.class, arguments));
    }
  }
}
