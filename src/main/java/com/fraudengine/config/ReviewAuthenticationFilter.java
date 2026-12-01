package com.fraudengine.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** A separate shared credential protects the review queue and review actions. */
@Component
public class ReviewAuthenticationFilter extends OncePerRequestFilter {
  private final String reviewKey;

  public ReviewAuthenticationFilter(
      @Value("${fraud.review-key:demo-review-key}") String reviewKey) {
    this.reviewKey = reviewKey;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    // Protect review actions: match one nonempty transaction ID segment and an optional trailing
    // slash.
    boolean reviewEndpoint =
        path.equals("/api/v1/transactions/reviews")
            || path.matches("/api/v1/transactions/[^/]+/review/?");
    if (reviewEndpoint) {
      String header = request.getHeader("Authorization");
      String supplied = header != null && header.startsWith("Bearer ") ? header.substring(7) : "";
      if (reviewKey.isBlank()
          || !MessageDigest.isEqual(
              reviewKey.getBytes(StandardCharsets.UTF_8),
              supplied.getBytes(StandardCharsets.UTF_8))) {
        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Review credential required");
        return;
      }
    }
    chain.doFilter(request, response);
  }
}
