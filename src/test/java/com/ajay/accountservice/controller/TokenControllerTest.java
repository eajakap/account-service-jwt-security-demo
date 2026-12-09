package com.ajay.accountservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.ajay.accountservice.service.TokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class TokenControllerTest {
  @Mock private TokenService service;
  @InjectMocks private TokenController controller;

  @Test
  void mapsIssuedTokenToBearerResponse() {
    when(service.createToken("ajay")).thenReturn(new TokenService.IssuedToken("synthetic-token", 120));
    var response = controller.createToken(new TokenController.TokenRequest("ajay"));
    assertThat(response).isEqualTo(new TokenController.TokenResponse("synthetic-token", "Bearer", 120));
  }

  @Test
  void translatesUnknownUserToBadRequest() {
    when(service.createToken("unknown")).thenThrow(new IllegalArgumentException("Unknown sample user"));
    var exception = assertThrows(ResponseStatusException.class,
        () -> controller.createToken(new TokenController.TokenRequest("unknown")));
    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(exception.getReason()).isEqualTo("Unknown sample user");
  }
}
