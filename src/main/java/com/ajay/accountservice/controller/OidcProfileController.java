package com.ajay.accountservice.controller;

import com.ajay.accountservice.model.OidcProfileResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Identity of the user signed in through OIDC browser login (keycloak profile). Exposes only
 * standard identity claims; ID, access, and refresh tokens are never returned.
 */
@RestController
@Profile("keycloak")
public class OidcProfileController {
  @GetMapping("/profile")
  public OidcProfileResponse profile(@AuthenticationPrincipal OidcUser user) {
    return new OidcProfileResponse(user.getSubject(), user.getPreferredUsername(), user.getEmail(),
        user.getGivenName(), user.getFamilyName());
  }
}
