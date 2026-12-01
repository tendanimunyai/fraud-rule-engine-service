package com.fraudengine.persistence.customer;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reads seeded customer identities in a stable order for the demo endpoint. */
public interface DemoCustomerRepository extends JpaRepository<DemoCustomerEntity, String> {
  List<DemoCustomerEntity> findAllByOrderByIdAsc();
}
