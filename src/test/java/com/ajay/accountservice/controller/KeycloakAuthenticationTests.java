package com.ajay.accountservice.controller;

import static com.ajay.accountservice.utils.TestJwksServer.keycloakClaims;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import com.ajay.accountservice.utils.SignedTokenTestSupport;
import com.ajay.accountservice.utils.TestJwksServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Keycloak-profile tests with real RS256 signatures. The production, Boot-configured decoder
 * fetches the test key from {@link TestJwksServer}; issuer and audience come from
 * {@code application-keycloak.yml} unchanged.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("keycloak")
class KeycloakAuthenticationTests {
  private static final TestJwksServer JWKS = TestJwksServer.get();

  @Autowired private MockMvc mockMvc;
  @Autowired private JwtDecoder jwtDecoder;

  @DynamicPropertySource
  static void jwkSetUri(DynamicPropertyRegistry registry) {
    registry.add(TestJwksServer.JWK_SET_URI_PROPERTY, JWKS::jwkSetUri);
    registry.add(TestJwksServer.OIDC_CLIENT_SECRET_PROPERTY, () -> TestJwksServer.SYNTHETIC_OIDC_CLIENT_SECRET);
  }

  @Test
  void productionDecoderAppliesCustomerIdValidatorAfterSignatureIssuerAudienceAndTimestamps() {
    var valid = keycloakClaims("ajay", "USER");
    assertThat(jwtDecoder.decode(JWKS.sign(valid)).getClaimAsString("customer_id")).isEqualTo("ajay");

    var withoutCustomerId = keycloakClaims(null, "USER");
    withoutCustomerId.put("sub", "ajay");
    assertThatThrownBy(() -> jwtDecoder.decode(JWKS.sign(withoutCustomerId)))
        .isInstanceOf(JwtValidationException.class)
        .hasMessageContaining("customer_id");
  }

  @Test
  void customerIdOwnsAccountsSortedByAccountId() throws Exception {
    perform(get("/api/accounts"), token("ajay", "USER"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].accountId").value("10001"))
        .andExpect(jsonPath("$[1].accountId").value("10002"));
    perform(get("/api/accounts"), token("john", "USER"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].accountId").value("20001"));
  }

  @Test
  void singleAccountRequiresCustomerIdOwnership() throws Exception {
    String ajay = token("ajay", "USER");
    perform(get("/api/accounts/10001"), ajay).andExpect(status().isOk())
        .andExpect(jsonPath("$.customerId").value("ajay"));
    perform(get("/api/accounts/20001"), ajay).andExpect(status().isForbidden());
    perform(get("/api/accounts/missing"), ajay).andExpect(status().isForbidden());
    perform(get("/api/admin"), ajay).andExpect(status().isForbidden());
  }

  @Test
  void adminOwnsNoAccountsAndDoesNotBypassOwnership() throws Exception {
    String admin = token("admin", "USER", "ADMIN");
    perform(get("/api/admin"), admin).andExpect(status().isOk());
    perform(get("/api/accounts"), admin).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    perform(get("/api/accounts/10001"), admin).andExpect(status().isForbidden());
  }

  @Test
  void ownershipComesFromCustomerIdNotSubjectOrUsername() throws Exception {
    var claims = keycloakClaims("john", "USER");
    claims.put("sub", "ajay");
    claims.put("preferred_username", "ajay");
    perform(get("/api/accounts"), JWKS.sign(claims))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].accountId").value("20001"));
    perform(get("/api/accounts/10001"), JWKS.sign(claims)).andExpect(status().isForbidden());
  }

  @Test
  void callerCannotOverrideCustomerIdWithRequestParameterOrHeader() throws Exception {
    mockMvc.perform(get("/api/accounts").param("customer_id", "john").header("customer_id", "john")
            .header("X-Customer-Id", "john").header("Authorization", "Bearer " + token("ajay", "USER")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].customerId").value("ajay"))
        .andExpect(jsonPath("$[1].customerId").value("ajay"));
  }

  @Test
  void missingCustomerIdIsAnInvalidTokenEvenWhenSubjectAndUsernameMatchAnOwner() throws Exception {
    var claims = keycloakClaims(null, "USER", "ADMIN");
    claims.put("sub", "ajay");
    claims.put("preferred_username", "ajay");
    String token = JWKS.sign(claims);
    for (String path : List.of("/api/accounts", "/api/accounts/10001", "/api/admin")) {
      perform(get(path), token)
          .andExpect(status().isUnauthorized())
          .andExpect(header().string("WWW-Authenticate", containsString("invalid_token")));
    }
  }

  static Stream<Arguments> invalidCustomerIds() {
    return Stream.of(
        Arguments.of("blank", ""),
        Arguments.of("whitespace", "  "),
        Arguments.of("punctuation", "ajay!"),
        Arguments.of("trailing newline", "ajay\n"),
        Arguments.of("65 characters", "a".repeat(65)),
        Arguments.of("array", List.of("ajay")),
        Arguments.of("number", 42),
        Arguments.of("object", Map.of("id", "ajay")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidCustomerIds")
  void invalidCustomerIdIsRejectedWith401(String description, Object customerId) throws Exception {
    var claims = keycloakClaims("ajay", "USER");
    claims.put("customer_id", customerId);
    perform(get("/api/accounts"), JWKS.sign(claims))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", containsString("invalid_token")));
  }

  @Test
  void customerIdAtMaximumLengthIsAccepted() throws Exception {
    perform(get("/api/accounts"), token("a".repeat(64), "USER"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
  }

  @Test
  void accountEndpointsRequireAccountsReadScopeAndAdminDoesNotBypassIt() throws Exception {
    var userWithoutScope = keycloakClaims("ajay", "USER");
    userWithoutScope.put("scope", "openid email profile");
    perform(get("/api/accounts"), JWKS.sign(userWithoutScope)).andExpect(status().isForbidden());
    perform(get("/api/accounts/10001"), JWKS.sign(userWithoutScope)).andExpect(status().isForbidden());

    var adminWithoutScope = keycloakClaims("ajay", "USER", "ADMIN");
    adminWithoutScope.put("scope", "openid email profile");
    perform(get("/api/accounts"), JWKS.sign(adminWithoutScope)).andExpect(status().isForbidden());
    perform(get("/api/admin"), JWKS.sign(adminWithoutScope)).andExpect(status().isOk());
  }

  @Test
  void onlyRealmRolesUserAndAdminAreAuthorities() throws Exception {
    perform(get("/api/admin"), token("ajay", "USER", "offline_access", "uma_authorization",
        "default-roles-account-demo", "admin")).andExpect(status().isForbidden());

    var clientRole = keycloakClaims("ajay", "USER");
    clientRole.put("resource_access", Map.of("account-service", Map.of("roles", List.of("ADMIN"))));
    perform(get("/api/admin"), JWKS.sign(clientRole)).andExpect(status().isForbidden());

    var rsaStyleAuthorities = keycloakClaims("ajay", "USER");
    rsaStyleAuthorities.put("authorities", List.of("ADMIN"));
    perform(get("/api/admin"), JWKS.sign(rsaStyleAuthorities)).andExpect(status().isForbidden());

    perform(get("/api/admin"), token("ajay", "ADMIN")).andExpect(status().isOk());
  }

  static Stream<Arguments> acceptedAudiences() {
    return Stream.of(
        Arguments.of("string", "account-service"),
        Arguments.of("single-element array", List.of("account-service")),
        Arguments.of("array with Keycloak account client", List.of("account-service", "account")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("acceptedAudiences")
  void acceptsAccountServiceAudienceInStringOrArrayForm(String description, Object audience) throws Exception {
    var claims = keycloakClaims("ajay", "USER");
    claims.put("aud", audience);
    perform(get("/api/accounts"), JWKS.sign(claims)).andExpect(status().isOk());
  }

  static Stream<Arguments> rejectedClaims() {
    long now = Instant.now().getEpochSecond();
    return Stream.of(
        Arguments.of("missing aud", "aud", null),
        Arguments.of("wrong aud", "aud", "account"),
        Arguments.of("wrong aud array", "aud", List.of("account", "broker")),
        Arguments.of("wrong issuer", "iss", "http://localhost:8180/realms/other-realm"),
        Arguments.of("issuer with trailing slash", "iss", TestJwksServer.ISSUER + "/"),
        Arguments.of("Docker-internal issuer", "iss", "http://keycloak:8080/realms/account-demo"),
        Arguments.of("missing issuer", "iss", null),
        Arguments.of("expired beyond clock skew", "exp", now - 120),
        Arguments.of("not yet valid beyond clock skew", "nbf", now + 120));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("rejectedClaims")
  void rejectsInvalidAudienceIssuerAndTimestamps(String description, String claim, Object value) throws Exception {
    var claims = keycloakClaims("ajay", "USER");
    if (value == null) {
      claims.remove(claim);
    } else {
      claims.put(claim, value);
    }
    perform(get("/api/accounts"), JWKS.sign(claims))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", containsString("invalid_token")));
  }

  @Test
  void tokenWithoutExpirationIsRejectedEvenWhenOtherwiseValid() throws Exception {
    var withoutExp = keycloakClaims("ajay", "USER");
    withoutExp.remove("exp");
    String token = JWKS.sign(withoutExp);

    assertThatThrownBy(() -> jwtDecoder.decode(token))
        .isInstanceOf(JwtValidationException.class)
        .hasMessageContaining("exp");
    for (String path : List.of("/api/accounts", "/api/accounts/10001")) {
      perform(get(path), token)
          .andExpect(status().isUnauthorized())
          .andExpect(header().string("WWW-Authenticate", containsString("invalid_token")));
    }
  }

  @Test
  void expirationTypeAndNotBeforeRulesAreUnchanged() throws Exception {
    var nonNumericExp = keycloakClaims("ajay", "USER");
    nonNumericExp.put("exp", "not-a-timestamp");
    perform(get("/api/accounts"), JWKS.sign(nonNumericExp)).andExpect(status().isUnauthorized());

    long now = Instant.now().getEpochSecond();
    var pastNotBefore = keycloakClaims("ajay", "USER");
    pastNotBefore.put("nbf", now - 10);
    perform(get("/api/accounts"), JWKS.sign(pastNotBefore)).andExpect(status().isOk());

    var withinClockSkew = keycloakClaims("ajay", "USER");
    withinClockSkew.put("iat", now - 120);
    withinClockSkew.put("exp", now - 30);
    withinClockSkew.put("nbf", now + 30);
    perform(get("/api/accounts"), JWKS.sign(withinClockSkew)).andExpect(status().isOk());
  }

  @Test
  void rejectsUntrustedSignaturesAndMalformedTokens() throws Exception {
    var claims = keycloakClaims("ajay", "USER");
    String valid = JWKS.sign(claims);
    var sameKidDifferentKey = TestJwksServer.generateKey(JWKS.signingKey().getKeyID());
    var unknownKid = TestJwksServer.generateKey("unknown-key");
    String unsigned = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes())
        + "." + valid.split("\\.")[1] + ".";
    String hmac = SignedTokenTestSupport.hmacToken("01234567890123456789012345678901", JwtClaimsSet.builder()
        .issuer(TestJwksServer.ISSUER).subject("ajay").audience(List.of(TestJwksServer.AUDIENCE))
        .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
        .claim("scope", "accounts.read").claim("customer_id", "ajay").build());

    for (String token : List.of(SignedTokenTestSupport.withInvalidSignature(valid),
        TestJwksServer.sign(sameKidDifferentKey, claims), TestJwksServer.sign(unknownKid, claims),
        unsigned, hmac, "malformed")) {
      perform(get("/api/accounts"), token).andExpect(status().isUnauthorized());
    }
    mockMvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
    perform(get("/api/accounts"), valid).andExpect(status().isOk());
  }

  @Test
  void publicEndpointsStayPublicAndInProcessIssuanceIsDenied() throws Exception {
    mockMvc.perform(get("/api/public")).andExpect(status().isOk());
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    mockMvc.perform(get("/api/admin")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
        .content("{\"username\":\"ajay\",\"password\":\"synthetic\"}")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON)
        .content("{\"username\":\"ajay\"}")).andExpect(status().isUnauthorized());
    String valid = token("ajay", "USER", "ADMIN");
    perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"), valid)
        .andExpect(status().isForbidden());
    perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content("{}"), valid)
        .andExpect(status().isForbidden());
  }

  private static String token(String customerId, String... realmRoles) {
    return JWKS.sign(keycloakClaims(customerId, realmRoles));
  }

  private ResultActions perform(
      org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String token)
      throws Exception {
    return mockMvc.perform(request.header("Authorization", "Bearer " + token));
  }
}
