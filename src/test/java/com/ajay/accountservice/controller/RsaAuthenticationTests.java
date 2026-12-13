package com.ajay.accountservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import com.ajay.accountservice.config.KeycloakOidcLoginConfig;
import com.ajay.accountservice.config.KeycloakSecurityConfig;
import com.ajay.accountservice.config.RsaSecurityConfig;
import com.ajay.accountservice.config.SecurityConfig;
import com.ajay.accountservice.utils.SignedTokenTestSupport;
import com.ajay.accountservice.service.RsaTokenService;
import com.ajay.accountservice.service.TokenService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("rsa")
class RsaAuthenticationTests {
  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private JwtDecoder jwtDecoder;
  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter;
  @Autowired private ApplicationContext context;

  @Test
  void rsaProfileRegistersOnlyRsaSecurityBeans() {
    RsaProfileIsolationAssertions.assertOnlyRsaSecurityBeans(context);
  }

  @Test
  void rsaLoginIsTheOnlyTokenIssuancePath() throws Exception {
    RsaProfileIsolationAssertions.assertRsaLoginIsTheOnlyTokenIssuancePath(mockMvc, objectMapper);
  }

  @Test
  void publicEndpointDoesNotRequireAuthentication() throws Exception {
    mockMvc.perform(get("/api/public"))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist("Set-Cookie"));
  }

  @Test
  void loginIssuesRsaTokenAndPreservesAccountOwnership() throws Exception {
    String token = login("ajay", "password123");
    var jwt = jwtDecoder.decode(token);
    assertThat(jwt.getHeaders().get("alg")).isEqualTo("RS256");
    assertThat(jwt.getSubject()).isEqualTo("ajay");
    assertThat(jwt.getClaimAsString("iss")).isEqualTo(RsaSecurityConfig.ISSUER);
    assertThat(jwt.getClaimAsString("scope")).isEqualTo("accounts.read");
    assertThat(jwt.getClaimAsStringList("authorities")).containsExactly("USER");
    assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plusSeconds(900));
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/20001").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/accounts/does-not-exist").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminAuthorityDoesNotBypassAccountOwnership() throws Exception {
    String token = login("admin", "admin123");
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void invalidCredentialsAndMalformedRequestsAreRejected() throws Exception {
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"username":"ajay","password":"wrong"}
                """))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
        .andExpect(status().isBadRequest());
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadRequest());
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\" \",\"password\":\" \"}"))
        .andExpect(status().isBadRequest());
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"unknown\",\"password\":\"wrong\"}"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void protectedEndpointsRejectMissingAndInvalidTokens() throws Exception {
    mockMvc.perform(get("/api/accounts/10001")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/admin")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer invalid"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void rejectsExpiredTokensAndTokensWithoutAccountScope() throws Exception {
    Instant now = Instant.now();
    var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
    var expired = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now.minusSeconds(600)).expiresAt(now.minusSeconds(300))
        .claim("scope", "accounts.read").build();
    String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(header, expired)).getTokenValue();
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + expiredToken))
        .andExpect(status().isUnauthorized());

    var noScope = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now).expiresAt(now.plusSeconds(900)).build();
    String noScopeToken = jwtEncoder.encode(JwtEncoderParameters.from(header, noScope)).getTokenValue();
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + noScopeToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void rejectsWrongSignatureAndIssuerEvenForOtherwiseValidTokens() throws Exception {
    String validToken = rsaToken(RsaSecurityConfig.ISSUER, "accounts.read", List.of("USER"));
    mockMvc.perform(get("/api/accounts/10001")
            .header("Authorization", "Bearer " + SignedTokenTestSupport.withInvalidSignature(validToken)))
        .andExpect(status().isUnauthorized());
    String wrongIssuer = rsaToken("another-issuer", "accounts.read", List.of("USER"));
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + wrongIssuer))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void invalidBearerTokenIsRejectedEvenOnPublicEndpoint() throws Exception {
    mockMvc.perform(get("/api/public").header("Authorization", "Bearer malformed"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void mapsArrayAuthoritiesAlongsideScope() throws Exception {
    assertAuthorityMapping(List.of("USER", "ADMIN"));
  }

  @Test
  void mapsSpaceDelimitedAuthoritiesAlongsideScope() throws Exception {
    assertAuthorityMapping("USER ADMIN");
  }

  @Test
  void adminWithoutAccountScopeCannotAccessOwnedAccount() throws Exception {
    String token = rsaToken(RsaSecurityConfig.ISSUER, null, List.of("ADMIN"));
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void accountScopeWithoutAdminDoesNotGrantAdminAccess() throws Exception {
    String token = rsaToken(RsaSecurityConfig.ISSUER, "accounts.read", List.of("USER"));
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void accountListReturnsOnlyLoggedInSubjectsAccountsSorted() throws Exception {
    String token = login("ajay", "password123");
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist("Set-Cookie"))
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].accountId").value("10001"))
        .andExpect(jsonPath("$[1].accountId").value("10002"))
        .andExpect(jsonPath("$[*].customerId", everyItem(is("ajay"))));
  }

  @Test
  void adminAccountListIsEmptyBecauseAdminDoesNotBypassOwnership() throws Exception {
    String token = login("admin", "admin123");
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
  }

  @Test
  void accountListRejectsMissingInvalidExpiredWrongIssuerAndUnscopedTokens() throws Exception {
    mockMvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer invalid"))
        .andExpect(status().isUnauthorized());
    Instant now = Instant.now();
    var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
    var expired = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now.minusSeconds(600)).expiresAt(now.minusSeconds(300))
        .claim("scope", "accounts.read").build();
    String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(header, expired)).getTokenValue();
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + expiredToken))
        .andExpect(status().isUnauthorized());
    String validToken = rsaToken(RsaSecurityConfig.ISSUER, "accounts.read", List.of("USER"));
    mockMvc.perform(get("/api/accounts")
            .header("Authorization", "Bearer " + SignedTokenTestSupport.withInvalidSignature(validToken)))
        .andExpect(status().isUnauthorized());
    String wrongIssuer = rsaToken("another-issuer", "accounts.read", List.of("USER"));
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + wrongIssuer))
        .andExpect(status().isUnauthorized());
    String userWithoutScope = rsaToken(RsaSecurityConfig.ISSUER, null, List.of("USER"));
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + userWithoutScope))
        .andExpect(status().isForbidden());
    String adminWithoutScope = rsaToken(RsaSecurityConfig.ISSUER, null, List.of("ADMIN"));
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + adminWithoutScope))
        .andExpect(status().isForbidden());
  }

  private void assertAuthorityMapping(Object authorities) throws Exception {
    String token = rsaToken(RsaSecurityConfig.ISSUER, "accounts.read", authorities);
    var authentication = jwtAuthenticationConverter.convert(jwtDecoder.decode(token));
    assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
        .containsExactlyInAnyOrder("SCOPE_accounts.read", "USER", "ADMIN");
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
  }

  private String rsaToken(String issuer, String scope, Object authorities) {
    Instant now = Instant.now();
    var claims = JwtClaimsSet.builder().issuer(issuer).subject("ajay")
        .issuedAt(now).expiresAt(now.plusSeconds(900));
    if (scope != null) {
      claims.claim("scope", scope);
    }
    if (authorities != null) {
      claims.claim("authorities", authorities);
    }
    return jwtEncoder.encode(JwtEncoderParameters.from(
        JwsHeader.with(SignatureAlgorithm.RS256).build(), claims.build())).getTokenValue();
  }

  private String login(String username, String password) throws Exception {
    String body = objectMapper.writeValueAsString(
        java.util.Map.of("username", username, "password", password));
    var result = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(header().doesNotExist("Set-Cookie"))
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.expiresIn").value(900))
        .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
  }
}

@SpringBootTest(properties = "security.jwt.secret=synthetic-combined-test-key-0123456789")
@AutoConfigureMockMvc
@ActiveProfiles({"local", "rsa"})
class RsaProfileIsolationTests {
  @Autowired private ApplicationContext context;
  @Autowired private MockMvc mockMvc;
  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private ObjectMapper objectMapper;

  @Test
  void rsaTakesPrecedenceOverLocalTokenIssuance() {
    RsaProfileIsolationAssertions.assertOnlyRsaSecurityBeans(context);
  }

  @Test
  void oidcBrowserLoginExistsOnlyInKeycloakMode() throws Exception {
    mockMvc.perform(get("/oauth2/authorization/keycloak")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/profile")).andExpect(status().isUnauthorized());
  }

  @Test
  void localTokenEndpointCannotIssueTokensWhenRsaIsActive() throws Exception {
    mockMvc.perform(get("/api/public")).andExpect(status().isOk());
    RsaProfileIsolationAssertions.assertRsaLoginIsTheOnlyTokenIssuancePath(mockMvc, objectMapper);
  }

  @Test
  void combinedProfilesUseOnlyRsaForSignedBearerAuthentication() throws Exception {
    Instant now = Instant.now();
    var claims = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now).expiresAt(now.plusSeconds(900)).claim("scope", "accounts.read")
        .claim("authorities", List.of("ADMIN")).build();
    String rsa = jwtEncoder.encode(JwtEncoderParameters.from(
        JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    String hmac = SignedTokenTestSupport.hmacToken("synthetic-combined-test-key-0123456789", claims);

    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + rsa))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + rsa))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + rsa))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].accountId").value("10001"))
        .andExpect(jsonPath("$[1].accountId").value("10002"));
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + hmac))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + hmac))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + hmac))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/auth/token").header("Authorization", "Bearer " + rsa)
            .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"ajay\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void combinedProfilesEnforceRsaTokenValidityAndAuthorities() throws Exception {
    Instant now = Instant.now();
    var validClaims = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now).expiresAt(now.plusSeconds(900)).claim("scope", "accounts.read")
        .claim("authorities", List.of("USER")).build();
    var expiredClaims = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now.minusSeconds(600)).expiresAt(now.minusSeconds(300))
        .claim("scope", "accounts.read").build();
    var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
    String valid = jwtEncoder.encode(JwtEncoderParameters.from(header, validClaims)).getTokenValue();
    String expired = jwtEncoder.encode(JwtEncoderParameters.from(header, expiredClaims)).getTokenValue();

    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + expired))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts/10001")
            .header("Authorization", "Bearer " + SignedTokenTestSupport.withInvalidSignature(valid)))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + valid))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + valid))
        .andExpect(status().isOk());
  }

  @Test
  void combinedProfilesRejectAccountListForValidRsaTokenWithoutAccountScope() throws Exception {
    Instant now = Instant.now();
    var unscopedClaims = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now).expiresAt(now.plusSeconds(900))
        .claim("authorities", List.of("USER")).build();
    String unscoped = jwtEncoder.encode(JwtEncoderParameters.from(
        JwsHeader.with(SignatureAlgorithm.RS256).build(), unscopedClaims)).getTokenValue();

    // A rejected bearer token yields 401 even on public endpoints, so 200 here proves the token is valid.
    mockMvc.perform(get("/api/public").header("Authorization", "Bearer " + unscoped))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + unscoped))
        .andExpect(status().isForbidden());
  }
}

/**
 * Isolation checks shared by every profile combination in which RSA mode wins ({@code rsa} and
 * {@code local,rsa}): only RSA issuance and validation beans exist, and {@code /auth/login} is the
 * only token-issuance path.
 */
final class RsaProfileIsolationAssertions {
  private RsaProfileIsolationAssertions() {
  }

  static void assertOnlyRsaSecurityBeans(ApplicationContext context) {
    assertThat(context.getBeansOfType(RsaSecurityConfig.class)).hasSize(1);
    assertThat(context.getBeansOfType(RsaAuthController.class)).hasSize(1);
    assertThat(context.getBeansOfType(RsaTokenService.class)).hasSize(1);
    assertThat(context.getBeansOfType(RsaDemoController.class)).hasSize(1);
    assertThat(context.getBeansOfType(SecurityFilterChain.class)).containsOnlyKeys("securityFilterChain");
    assertThat(context.getBeansOfType(JwtEncoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(JwtDecoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(SecurityConfig.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenController.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenService.class)).isEmpty();
    assertThat(context.getBeansOfType(KeycloakSecurityConfig.class)).isEmpty();
    assertThat(context.getBeansOfType(KeycloakOidcLoginConfig.class)).isEmpty();
    assertThat(context.getBeansOfType(OidcProfileController.class)).isEmpty();
    assertThat(context.getBeansOfType(ClientRegistrationRepository.class)).isEmpty();
  }

  static void assertRsaLoginIsTheOnlyTokenIssuancePath(MockMvc mockMvc, ObjectMapper objectMapper)
      throws Exception {
    String localTokenRequest = "{\"username\":\"ajay\"}";
    mockMvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON)
            .content(localTokenRequest))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.accessToken").doesNotExist());

    var login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"ajay\",\"password\":\"password123\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andReturn();
    String rsaToken = objectMapper.readTree(login.getResponse().getContentAsString())
        .get("accessToken").asText();
    assertThat(rsaToken).isNotBlank();

    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + rsaToken))
        .andExpect(status().isOk());
    mockMvc.perform(post("/api/auth/token").header("Authorization", "Bearer " + rsaToken)
            .contentType(MediaType.APPLICATION_JSON).content(localTokenRequest))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.accessToken").doesNotExist());
  }
}
