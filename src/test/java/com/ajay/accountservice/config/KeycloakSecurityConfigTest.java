package com.ajay.accountservice.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakSecurityConfigTest {
  private final KeycloakSecurityConfig config = new KeycloakSecurityConfig();

  @Test
  void authenticationNameIsCustomerIdNotSubjectOrUsername() {
    var jwt = jwt().subject("5f0c1d2e-0000-4000-8000-000000000001")
        .claim("preferred_username", "john").claim("customer_id", "ajay").build();
    assertThat(config.jwtAuthenticationConverter().convert(jwt).getName()).isEqualTo("ajay");
  }

  @Test
  void authenticationNameIsNullWithoutCustomerIdAndNeverFallsBackToSubject() {
    var jwt = jwt().subject("ajay").claim("preferred_username", "ajay").build();
    assertThat(config.jwtAuthenticationConverter().convert(jwt).getName()).isNull();
  }

  @Test
  void mapsScopesAndOnlyAllowListedRealmRoles() {
    var jwt = jwt().claim("customer_id", "ajay")
        .claim("scope", "openid accounts.read email profile")
        .claim("realm_access", Map.of("roles", List.of(
            "USER", "ADMIN", "offline_access", "uma_authorization", "default-roles-account-demo", "admin")))
        .claim("resource_access", Map.of("account", Map.of("roles", List.of("manage-account", "ADMIN"))))
        .claim("authorities", List.of("ADMIN", "SUPERUSER"))
        .build();
    assertThat(authorities(jwt)).containsExactlyInAnyOrder(
        "SCOPE_openid", "SCOPE_accounts.read", "SCOPE_email", "SCOPE_profile", "USER", "ADMIN");
  }

  @Test
  void ignoresRolesOutsideRealmAccess() {
    var jwt = jwt().claim("customer_id", "ajay").claim("scope", "openid")
        .claim("resource_access", Map.of("account-service", Map.of("roles", List.of("ADMIN"))))
        .claim("authorities", List.of("ADMIN"))
        .build();
    assertThat(authorities(jwt)).containsExactly("SCOPE_openid");
  }

  static Stream<Arguments> malformedRealmAccess() {
    return Stream.of(
        Arguments.of("realm_access is a string", "ADMIN"),
        Arguments.of("roles is a string", Map.of("roles", "ADMIN")),
        Arguments.of("roles missing", Map.of("groups", List.of("ADMIN"))),
        Arguments.of("non-string roles", Map.of("roles", List.of(1, Map.of("name", "ADMIN")))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("malformedRealmAccess")
  void malformedRealmAccessGrantsNoRoles(String description, Object realmAccess) {
    var jwt = jwt().claim("customer_id", "ajay").claim("realm_access", realmAccess).build();
    assertThat(authorities(jwt)).isEmpty();
  }

  @Test
  void duplicateRealmRolesAreMappedOnce() {
    var jwt = jwt().claim("customer_id", "ajay")
        .claim("realm_access", Map.of("roles", Arrays.asList("USER", "USER", null))).build();
    assertThat(authorities(jwt)).containsExactly("USER");
  }

  @ParameterizedTest
  @ValueSource(strings = {"ajay", "john", "admin", "a", "customer_42-X",
      "abcdefghijklmnopqrstuvwxyzabcdefghijklmnopqrstuvwxyzABCDEFGHIJKL"})
  void acceptsSingleStringCustomerIdsMatchingPattern(String customerId) {
    assertThat(customerId.length()).isLessThanOrEqualTo(64);
    assertThat(config.customerIdValidator().validate(jwt().claim("customer_id", customerId).build())
        .hasErrors()).isFalse();
  }

  static Stream<Arguments> invalidCustomerIds() {
    return Stream.of(
        Arguments.of("blank", ""),
        Arguments.of("whitespace", "   "),
        Arguments.of("trailing newline", "ajay\n"),
        Arguments.of("punctuation", "ajay!"),
        Arguments.of("space inside", "aj ay"),
        Arguments.of("65 characters", "a".repeat(65)),
        Arguments.of("array", List.of("ajay")),
        Arguments.of("number", 42),
        Arguments.of("object", Map.of("id", "ajay")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidCustomerIds")
  void rejectsInvalidCustomerIdsAsInvalidToken(String description, Object customerId) {
    var result = config.customerIdValidator().validate(jwt().claim("customer_id", customerId).build());
    assertThat(result.getErrors()).extracting(OAuth2Error::getErrorCode).containsExactly("invalid_token");
  }

  @Test
  void rejectsMissingCustomerIdAsInvalidToken() {
    var result = config.customerIdValidator().validate(jwt().subject("ajay").build());
    assertThat(result.getErrors()).extracting(OAuth2Error::getErrorCode).containsExactly("invalid_token");
  }

  @Test
  void expirationValidatorRequiresExpButNotNotBefore() {
    var validator = config.expirationRequiredValidator();
    var withExp = jwt().expiresAt(java.time.Instant.now().plusSeconds(300)).build();
    assertThat(validator.validate(withExp).hasErrors()).isFalse();
    var withoutExp = jwt().notBefore(java.time.Instant.now()).build();
    assertThat(validator.validate(withoutExp).getErrors())
        .extracting(OAuth2Error::getErrorCode).containsExactly("invalid_token");
  }

  private List<String> authorities(Jwt jwt) {
    return config.jwtAuthenticationConverter().convert(jwt).getAuthorities().stream()
        .map(GrantedAuthority::getAuthority).toList();
  }

  private static Jwt.Builder jwt() {
    return Jwt.withTokenValue("synthetic-token").header("alg", "RS256").subject("subject");
  }
}
