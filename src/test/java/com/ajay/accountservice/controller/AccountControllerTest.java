package com.ajay.accountservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import com.ajay.accountservice.model.Account;
import com.ajay.accountservice.service.AccountService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

@ExtendWith(MockitoExtension.class)
class AccountControllerTest {
  @Mock private AccountService service;
  @InjectMocks private AccountController controller;
  private final Jwt jwt = Jwt.withTokenValue("synthetic-token")
      .header("alg", "RS256").subject("ajay").build();
  private final Account account = new Account("10001", "ajay", "CHECKING", BigDecimal.TEN);

  @Test
  void returnsOwnedAccount() {
    when(service.getAccount("10001")).thenReturn(Optional.of(account));
    var response = controller.getAccount("10001", jwt);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isEqualTo(account);
  }

  @Test
  void rejectsOtherOwnersWithoutReturningAccountData() {
    when(service.getAccount("10001")).thenReturn(Optional.of(account));
    var otherUser = Jwt.withTokenValue("synthetic-token").header("alg", "RS256").subject("admin").build();
    var response = controller.getAccount("10001", otherUser);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(response.getBody()).isNull();
  }

  @Test
  void listsAccountsForVerifiedSubjectOnly() {
    var owned = List.of(account, new Account("10002", "ajay", "SAVINGS", BigDecimal.ONE));
    when(service.getAccountsForCustomer("ajay")).thenReturn(owned);
    assertThat(controller.getAccounts(jwt)).isEqualTo(owned);
    verify(service).getAccountsForCustomer("ajay");
    verifyNoMoreInteractions(service);
  }

  @Test
  void listReturnsEmptyListForSubjectWithoutAccounts() {
    var admin = Jwt.withTokenValue("synthetic-token").header("alg", "RS256").subject("admin")
        .claim("authorities", List.of("ADMIN")).build();
    when(service.getAccountsForCustomer("admin")).thenReturn(List.of());
    assertThat(controller.getAccounts(admin)).isEmpty();
  }

  @Test
  void unknownAccountReturnsForbiddenWithoutBody() {
    when(service.getAccount("missing")).thenReturn(Optional.empty());
    var response = controller.getAccount("missing", jwt);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(response.getBody()).isNull();
  }
}
