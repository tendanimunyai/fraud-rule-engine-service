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

/** Protects rule mutations with a separately configured administrator credential. */
@Component
public class RuleAdminAuthenticationFilter extends OncePerRequestFilter {
  private final String adminKey;

  public RuleAdminAuthenticationFilter(
      @Value("${fraud.rule-admin-key:demo-rule-admin-key}") String adminKey) {
    this.adminKey = adminKey;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (isRuleWrite(request) && !hasValidKey(request)) {
      response.sendError(
          HttpServletResponse.SC_UNAUTHORIZED, "Rule administrator credential required");
      return;
    }
    chain.doFilter(request, response);
  }

  private boolean isRuleWrite(HttpServletRequest request) {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    boolean isRulePath =
        path.equals("/api/v1/fraud-rules") || path.startsWith("/api/v1/fraud-rules/");
    boolean isRead = request.getMethod().equals("GET") || request.getMethod().equals("HEAD");
    return isRulePath && !isRead;
  }

  private boolean hasValidKey(HttpServletRequest request) {
    String authorization = request.getHeader("Authorization");
    String supplied =
        authorization != null && authorization.startsWith("Bearer ")
            ? authorization.substring(7)
            : "";
    // An absent configured key disables writes, and constant-time comparison protects the key.
    return !adminKey.isBlank()
        && MessageDigest.isEqual(
            adminKey.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
  }
}
