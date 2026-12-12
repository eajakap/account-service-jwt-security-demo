package com.ajay.accountservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import com.ajay.accountservice.service.TokenService;
import com.ajay.accountservice.utils.SignedTokenTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "security.jwt.secret=synthetic-default-test-key-0123456789")
@AutoConfigureMockMvc
class AccountServiceApplicationTests {
  private static final String TEST_KEY = "synthetic-default-test-key-0123456789";
  @Autowired private ApplicationContext context;
  @Autowired private MockMvc mockMvc;

  @Test
  void defaultProfileValidatesHmacButDoesNotRegisterAnIssuer() throws Exception {
    assertThat(context.getBeansOfType(JwtDecoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(JwtEncoder.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenController.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenService.class)).isEmpty();
    assertThat(context.getBeansOfType(RsaAuthController.class)).isEmpty();
    assertThat(context.getBeansOfType(ClientRegistrationRepository.class)).isEmpty();
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/10001")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/auth/token")).andExpect(status().isNotFound());
    mockMvc.perform(get("/oauth2/authorization/keycloak")).andExpect(status().isUnauthorized());
  }

  @Test
  void defaultProfileAuthenticatesSignedTokensAndEnforcesScopeAndOwnership() throws Exception {
    String scoped = token(claims().claim("scope", "other accounts.read").build());
    String scp = token(claims().claim("scp", List.of("accounts.read")).build());
    String authoritiesOnly = token(claims().claim("authorities", List.of("SCOPE_accounts.read", "ADMIN")).build());

    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + scoped))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + scp))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/20001").header("Authorization", "Bearer " + scoped))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + authoritiesOnly))
        .andExpect(status().isForbidden());
  }

  @Test
  void defaultProfileRejectsInvalidSignedTokensAndInvalidBearerOnPublicHealth() throws Exception {
    Instant now = Instant.now();
    String valid = token(claims().claim("scope", "accounts.read").build());
    String expired = token(JwtClaimsSet.builder().subject("ajay").issuedAt(now.minusSeconds(600))
        .expiresAt(now.minusSeconds(300)).claim("scope", "accounts.read").build());

    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer malformed"))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + expired))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts/10001")
            .header("Authorization", "Bearer " + SignedTokenTestSupport.withInvalidSignature(valid)))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/actuator/health").header("Authorization", "Bearer malformed"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void defaultProfileAccountListRequiresScopeAndReturnsOnlyOwnedAccounts() throws Exception {
    Instant now = Instant.now();
    String scoped = token(claims().claim("scope", "accounts.read").build());
    String unscoped = token(claims().claim("scope", "other").build());
    String authoritiesOnly = token(claims().claim("authorities", List.of("SCOPE_accounts.read", "ADMIN")).build());
    String expired = token(JwtClaimsSet.builder().subject("ajay").issuedAt(now.minusSeconds(600))
        .expiresAt(now.minusSeconds(300)).claim("scope", "accounts.read").build());
    String noAccounts = token(JwtClaimsSet.builder().subject("nobody").issuedAt(now)
        .expiresAt(now.plusSeconds(900)).claim("scope", "accounts.read").build());

    mockMvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + expired))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts")
            .header("Authorization", "Bearer " + SignedTokenTestSupport.withInvalidSignature(scoped)))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + unscoped))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + authoritiesOnly))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + scoped))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].accountId").value("10001"))
        .andExpect(jsonPath("$[1].accountId").value("10002"));
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + noAccounts))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
  }

  private JwtClaimsSet.Builder claims() {
    Instant now = Instant.now();
    return JwtClaimsSet.builder().subject("ajay").issuedAt(now).expiresAt(now.plusSeconds(900));
  }

  private String token(JwtClaimsSet claims) {
    return SignedTokenTestSupport.hmacToken(TEST_KEY, claims);
  }
}
