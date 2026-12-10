package com.ajay.accountservice.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import com.ajay.accountservice.model.Account;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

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

  @Test
  void returnsOnlyCustomerAccountsSortedByAccountId() {
    assertThat(service.getAccountsForCustomer("ajay"))
        .extracting(com.ajay.accountservice.model.Account::accountId)
        .containsExactly("10001", "10002");
    assertThat(service.getAccountsForCustomer("john"))
        .extracting(com.ajay.accountservice.model.Account::accountId)
        .containsExactly("20001");
  }

  @Test
  void sortsCustomerAccountsEvenWhenStorageIteratesInDescendingOrder() throws Exception {
    // Map.of iteration order is randomized per JVM, so seed a deterministic descending order
    // to prove the explicit sort rather than relying on an accidental storage order.
    var descending = new LinkedHashMap<String, Account>();
    descending.put("10003", new Account("10003", "ajay", "SAVINGS", BigDecimal.ONE));
    descending.put("20001", new Account("20001", "john", "CHECKING", BigDecimal.ONE));
    descending.put("10002", new Account("10002", "ajay", "SAVINGS", BigDecimal.ONE));
    descending.put("10001", new Account("10001", "ajay", "CHECKING", BigDecimal.ONE));
    var accountsField = AccountService.class.getDeclaredField("accounts");
    accountsField.setAccessible(true);
    accountsField.set(service, descending);

    assertThat(service.getAccountsForCustomer("ajay"))
        .extracting(Account::accountId)
        .containsExactly("10001", "10002", "10003");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"admin", "unknown", "", "AJAY"})
  void customerWithoutAccountsGetsEmptyList(String customerId) {
    assertThat(service.getAccountsForCustomer(customerId)).isEmpty();
  }
}
