package com.ajay.accountservice.service;
import com.ajay.accountservice.model.Account;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
@Service
public class AccountService {
  private final Map<String, Account> accounts = Map.of(
    "10001", new Account("10001", "ajay", "CHECKING", new BigDecimal("2500.00")),
    "10002", new Account("10002", "ajay", "SAVINGS", new BigDecimal("10000.00")),
    "20001", new Account("20001", "john", "CHECKING", new BigDecimal("5000.00"))
  );
  public Optional<Account> getAccount(String accountId) { return Optional.ofNullable(accounts.get(accountId)); }
  public List<Account> getAccountsForCustomer(String customerId) {
    return accounts.values().stream()
      .filter(account -> account.customerId().equals(customerId))
      .sorted(Comparator.comparing(Account::accountId))
      .toList();
  }
}
