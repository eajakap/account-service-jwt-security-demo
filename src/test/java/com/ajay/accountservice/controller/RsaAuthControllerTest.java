package com.ajay.accountservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.ajay.accountservice.model.LoginRequest;
import com.ajay.accountservice.model.LoginResponse;
import com.ajay.accountservice.service.RsaTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class RsaAuthControllerTest {
  @Mock private RsaTokenService service;
  @InjectMocks private RsaAuthController controller;

  @Test
  void successfulLoginReturnsUncacheableTokenResponse() {
    var token = new LoginResponse("synthetic-token", "Bearer", 900);
    when(service.login("ajay", "synthetic-password")).thenReturn(token);
    var response = controller.login(new LoginRequest("ajay", "synthetic-password"));
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
    assertThat(response.getBody()).isEqualTo(token);
  }

  @Test
  void authenticationFailureReturnsGenericUnauthorizedReason() {
    when(service.login("unknown", "synthetic-password"))
        .thenThrow(new BadCredentialsException("Internal authentication detail"));
    var exception = assertThrows(ResponseStatusException.class,
        () -> controller.login(new LoginRequest("unknown", "synthetic-password")));
    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(exception.getReason()).isEqualTo("Invalid username or password");
  }
}
