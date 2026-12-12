package com.ajay.accountservice.controller;

import static com.ajay.accountservice.utils.TestJwksServer.keycloakClaims;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import com.ajay.accountservice.config.KeycloakOidcLoginConfig;
import com.ajay.accountservice.config.KeycloakSecurityConfig;
import com.ajay.accountservice.config.RsaSecurityConfig;
import com.ajay.accountservice.config.SecurityConfig;
import com.ajay.accountservice.service.RsaTokenService;
import com.ajay.accountservice.service.TokenService;
import com.ajay.accountservice.utils.SignedTokenTestSupport;
import com.ajay.accountservice.utils.TestJwksServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Any profile combination containing {@code keycloak} must activate only Keycloak security: the
 * Keycloak resource-server chain plus the Keycloak OIDC browser-login chain, and no HMAC/RSA
 * chain, decoder, encoder, users, or token issuer. Each concrete subclass below runs the same
 * checks for one combination.
 */
@SpringBootTest(properties = "security.jwt.secret=" + KeycloakProfileIsolationTests.HMAC_TEST_KEY)
@AutoConfigureMockMvc
abstract class KeycloakProfileIsolationTests {
  static final String HMAC_TEST_KEY = "synthetic-isolation-test-key-0123456789";

  @Autowired private ApplicationContext context;
  @Autowired private MockMvc mockMvc;

  @DynamicPropertySource
  static void jwkSetUri(DynamicPropertyRegistry registry) {
    registry.add(TestJwksServer.JWK_SET_URI_PROPERTY, TestJwksServer.get()::jwkSetUri);
    registry.add(TestJwksServer.OIDC_CLIENT_SECRET_PROPERTY, () -> TestJwksServer.SYNTHETIC_OIDC_CLIENT_SECRET);
  }

  @Test
  void onlyKeycloakResourceServerBeansAreActive() {
    assertThat(context.getBeansOfType(KeycloakSecurityConfig.class)).hasSize(1);
    assertThat(context.getBeansOfType(SecurityConfig.class)).isEmpty();
    assertThat(context.getBeansOfType(RsaSecurityConfig.class)).isEmpty();
    assertThat(context.getBeansOfType(KeycloakOidcLoginConfig.class)).hasSize(1);
    assertThat(context.getBeansOfType(SecurityFilterChain.class))
        .containsOnlyKeys("securityFilterChain", "oidcLoginSecurityFilterChain");
    assertThat(context.getBeansOfType(JwtDecoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(JwtEncoder.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenController.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenService.class)).isEmpty();
    assertThat(context.getBeansOfType(RsaAuthController.class)).isEmpty();
    assertThat(context.getBeansOfType(RsaTokenService.class)).isEmpty();
    assertThat(context.getBeansOfType(UserDetailsService.class)).isEmpty();
    assertThat(context.getBeansOfType(AuthenticationManager.class)).isEmpty();
    assertThat(context.getBeansOfType(PasswordEncoder.class)).isEmpty();
    assertThat(context.getBeansOfType(RsaDemoController.class)).hasSize(1);
  }

  @Test
  void acceptsOnlyKeycloakTokensAndUsesCustomerIdOwnership() throws Exception {
    String keycloak = TestJwksServer.get().sign(keycloakClaims("ajay", "USER"));
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + keycloak))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2));

    Instant now = Instant.now();
    var localStyle = JwtClaimsSet.builder().issuer("account-service-local").subject("ajay")
        .issuedAt(now).expiresAt(now.plusSeconds(300)).claim("scope", "accounts.read")
        .claim("customer_id", "ajay").claim("authorities", List.of("ADMIN")).build();
    String hmac = SignedTokenTestSupport.hmacToken(HMAC_TEST_KEY, localStyle);
    var rsaStyle = keycloakClaims("ajay", "USER", "ADMIN");
    rsaStyle.put("iss", RsaSecurityConfig.ISSUER);
    String rsaFromAnotherKey = TestJwksServer.sign(TestJwksServer.generateKey("rsa-demo-key"), rsaStyle);

    for (String token : List.of(hmac, rsaFromAnotherKey)) {
      mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + token))
          .andExpect(status().isUnauthorized());
      mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
          .andExpect(status().isUnauthorized());
    }
  }

  @Test
  void inProcessTokenIssuanceIsUnavailable() throws Exception {
    mockMvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON)
        .content("{\"username\":\"ajay\"}")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
        .content("{\"username\":\"ajay\",\"password\":\"synthetic\"}")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/public")).andExpect(status().isOk());
  }
}

@ActiveProfiles("keycloak")
class KeycloakOnlyProfileIsolationTests extends KeycloakProfileIsolationTests {}

@ActiveProfiles({"local", "keycloak"})
class LocalKeycloakProfileIsolationTests extends KeycloakProfileIsolationTests {}

@ActiveProfiles({"rsa", "keycloak"})
class RsaKeycloakProfileIsolationTests extends KeycloakProfileIsolationTests {}

@ActiveProfiles({"local", "rsa", "keycloak"})
class LocalRsaKeycloakProfileIsolationTests extends KeycloakProfileIsolationTests {}
