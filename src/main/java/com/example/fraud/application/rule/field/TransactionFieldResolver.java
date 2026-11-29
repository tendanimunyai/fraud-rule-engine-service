package com.example.fraud.application.rule.field;

import com.example.fraud.domain.rule.RuleField;
import com.example.fraud.domain.transaction.TransactionEvent;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Maps a rule field to its normalized value from a transaction event. */
@Component
public class TransactionFieldResolver {
  public Optional<String> resolve(RuleField field, String attributeKey, TransactionEvent event) {
    // ATTRIBUTE lets rules target new event keys without adding a Java enum entry.
    return switch (field) {
      case AMOUNT -> Optional.of(event.amount().toPlainString());
      case COUNTRY_CODE -> Optional.of(event.countryCode());
      case CATEGORY -> Optional.of(event.category().name());
      case CURRENCY -> Optional.of(event.currency());
      case MERCHANT_NAME -> Optional.ofNullable(event.merchantName());
      case CUSTOMER_ID -> Optional.of(event.customerId());
      case ATTRIBUTE -> Optional.ofNullable(event.attributes().get(attributeKey));
    };
  }
}
