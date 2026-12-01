package com.fraudengine.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** Verifies request ID assignment and cleanup when request processing fails. */
class RequestCorrelationFilterTest {
  @Test
  void sets_a_server_generated_id_and_clears_it_after_failure() {
    var request = new MockHttpServletRequest();
    request.addHeader("X-Request-Id", "untrusted-input");
    var response = new MockHttpServletResponse();
    var filter = new RequestCorrelationFilter();
    assertThatThrownBy(
            () ->
                filter.doFilter(
                    request,
                    response,
                    (req, res) -> {
                      assertThat(MDC.get("requestId"))
                          .isEqualTo(response.getHeader("X-Request-Id"))
                          .isNotEqualTo("untrusted-input");
                      throw new ServletException("failure");
                    }))
        .isInstanceOf(ServletException.class);
    assertThat(MDC.get("requestId")).isNull();
  }
}
