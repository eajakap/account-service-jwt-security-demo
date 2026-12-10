package com.ajay.accountservice.controller;

import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("rsa | keycloak")
public class RsaDemoController {
  @GetMapping("/api/public")
  public Map<String, String> publicEndpoint() {
    return Map.of("message", "This endpoint is public");
  }

  @GetMapping("/api/admin")
  public Map<String, String>adminEndpoint() {
    return Map.of("message", "This endpoint requires ADMIN authority");
  }
}
