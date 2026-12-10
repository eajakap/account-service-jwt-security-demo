package com.ajay.accountservice.controller;
import com.ajay.accountservice.model.Account;
import com.ajay.accountservice.service.AccountService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
/**
 * The authentication name is the verified owner identity: the JWT subject in the local and RSA
 * profiles, and the {@code customer_id} claim in the keycloak profile.
 */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {
  private final AccountService accountService;
  public AccountController(AccountService accountService) { this.accountService = accountService; }
  @GetMapping
  public List<Account> getAccounts(Authentication authentication) {
    return accountService.getAccountsForCustomer(authentication.getName());
  }
  @GetMapping("/{accountId}")
  public ResponseEntity<Account> getAccount(@PathVariable String accountId, Authentication authentication) {
    String customerId = authentication.getName();
    return accountService.getAccount(accountId)
      .filter(account -> account.customerId().equals(customerId))
      .map(ResponseEntity::ok)
      .orElseGet(() -> ResponseEntity.status(403).build());
  }
}
