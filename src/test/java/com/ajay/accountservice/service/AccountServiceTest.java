package com.ajay.accountservice.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AccountServiceTest {
  private final AccountService service = new AccountService();

  @ParameterizedTest
  @CsvSource({
      "10001, ajay, CHECKING, 2500.00",
      "10002, ajay, SAVINGS, 10000.00",
      "20001, john, CHECKING, 5000.00"
  })
  void returnsSampleAccount(String id, String owner, String type, BigDecimal balance) {
    assertThat(service.getAccount(id)).hasValue(
        new com.ajay.accountservice.model.Account(id, owner, type, balance));
  }

  @Test
  void unknownAccountIsEmpty() {
    assertThat(service.getAccount("missing")).isEmpty();
  }
}
