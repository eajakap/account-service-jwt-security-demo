package com.ajay.accountservice.controller;

import com.ajay.accountservice.service.RsaTokenService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("rsa")
public class RsaAuthController {
  private final RsaTokenService tokenService;

  public RsaAuthController(RsaTokenService tokenService) {
    this.tokenService = tokenService;
  }

  @PostMapping("/auth/login")
  public ResponseEntity<RsaTokenService.IssuedToken> login(@Valid @RequestBody LoginRequest request) {
    try {
      return ResponseEntity.ok().cacheControl(CacheControl.noStore())
          .body(tokenService.login(request.username(), request.password()));
    } catch (AuthenticationException exception) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
    }
  }

  public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
}
