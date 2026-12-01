package com.fraudengine.api.customer;

import com.fraudengine.persistence.customer.DemoCustomerRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lists synthetic customer identities for use in the demo console. */
@RestController
@RequestMapping("/api/v1/demo/customers")
@RequiredArgsConstructor
public class DemoCustomerController {
  private final DemoCustomerRepository customers;

  @GetMapping
  public List<DemoCustomer> list() {
    return customers.findAllByOrderByIdAsc().stream()
        .map(customer -> new DemoCustomer(customer.getId(), customer.getDisplayName()))
        .toList();
  }

  /** Customer identity and display name returned by the demo endpoint. */
  public record DemoCustomer(String id, String displayName) {}
}
