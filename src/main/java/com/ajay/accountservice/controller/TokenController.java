package com.ajay.accountservice.controller;

import com.ajay.accountservice.service.TokenService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@Profile("local & !rsa & !keycloak")
public class TokenController {
  private final TokenService tokenService;

  public TokenController(TokenService tokenService) {
    this.tokenService = tokenService;
  }

  @PostMapping("/token")
  public TokenResponse createToken(@RequestBody TokenRequest request) {
    try {
      TokenService.IssuedToken token = tokenService.createToken(request.username());
      return new TokenResponse(token.accessToken(), "Bearer", token.expiresIn());
    } catch (IllegalArgumentException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
  }

  public record TokenRequest(String username) {}

  public record TokenResponse(String accessToken, String tokenType, long expiresIn) {}
}
