package com.fraudengine.persistence.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

/** Synthetic customer identity seeded for demonstration scenarios. */
@Entity
@Table(name = "demo_customer")
@Getter
public class DemoCustomerEntity {
  @Id
  @Column(length = 100)
  private String id;

  @Column(name = "display_name", nullable = false, length = 200)
  private String displayName;

  protected DemoCustomerEntity() {}
}
