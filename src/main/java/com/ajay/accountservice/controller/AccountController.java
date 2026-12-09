package com.ajay.accountservice.controller;
import com.ajay.accountservice.model.Account;
import com.ajay.accountservice.service.AccountService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/accounts")
public class AccountController {
  private final AccountService accountService;
  public AccountController(AccountService accountService) { this.accountService = accountService; }
  @GetMapping("/{accountId}")
  public ResponseEntity<Account> getAccount(@PathVariable String accountId, @AuthenticationPrincipal Jwt jwt) {
    String customerId = jwt.getSubject();
    return accountService.getAccount(accountId)
      .filter(account -> account.customerId().equals(customerId))
      .map(ResponseEntity::ok)
      .orElseGet(() -> ResponseEntity.status(403).build());
  }
}
