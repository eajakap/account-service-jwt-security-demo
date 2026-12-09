package com.ajay.accountservice.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPair;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;

class RsaSecurityConfigTest {
  private static final RsaSecurityConfig CONFIG = new RsaSecurityConfig();
  private static KeyPair keyPair;

  @BeforeAll
  static void generateKeyPair() {
    keyPair = CONFIG.rsaKeyPair();
  }

  @Test
  void generates2048BitRsaKeysAndCompatibleEncoderDecoder() {
    assertThat(((RSAPublicKey) keyPair.getPublic()).getModulus().bitLength()).isEqualTo(2048);
    String token = token(keyPair, RsaSecurityConfig.ISSUER, Instant.now().plusSeconds(300));
    var jwt = CONFIG.jwtDecoder(keyPair).decode(token);
    assertThat(jwt.getSubject()).isEqualTo("ajay");
    assertThat(jwt.getHeaders().get("alg")).isEqualTo("RS256");
  }

  @Test
  void rejectsTokenSignedWithAnotherKeyPair() {
    String token = token(CONFIG.rsaKeyPair(), RsaSecurityConfig.ISSUER, Instant.now().plusSeconds(300));
    var decoder = CONFIG.jwtDecoder(keyPair);
    assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsUnexpectedIssuer() {
    String token = token(keyPair, "unexpected-issuer", Instant.now().plusSeconds(300));
    var decoder = CONFIG.jwtDecoder(keyPair);
    assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsExpiredToken() {
    String token = token(keyPair, RsaSecurityConfig.ISSUER, Instant.now().minusSeconds(300));
    var decoder = CONFIG.jwtDecoder(keyPair);
    assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
  }

  static List<Object> authorities() {
    return List.of(List.of("USER", "ADMIN"), "USER ADMIN");
  }

  @ParameterizedTest
  @MethodSource("authorities")
  void combinesScopeAndUnprefixedAuthorities(Object authorities) {
    var jwt = Jwt.withTokenValue("synthetic-token").header("alg", "RS256").subject("admin")
        .claim("scope", "accounts.read")
        .claim("authorities", authorities).build();
    var authentication = CONFIG.jwtAuthenticationConverter().convert(jwt);
    assertThat(authentication.getName()).isEqualTo("admin");
    assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
        .containsExactlyInAnyOrder("SCOPE_accounts.read", "USER", "ADMIN");
  }

  @Test
  void missingAuthorityClaimsGrantNoPermissions() {
    var jwt = Jwt.withTokenValue("synthetic-token").header("alg", "RS256").subject("ajay").build();
    assertThat(CONFIG.jwtAuthenticationConverter().convert(jwt).getAuthorities()).isEmpty();
  }

  @Test
  void passwordEncoderHashesAndChecksPasswords() {
    var encoder = CONFIG.passwordEncoder();
    String hash = encoder.encode("synthetic-password");
    assertThat(hash).isNotEqualTo("synthetic-password");
    assertThat(encoder.matches("synthetic-password", hash)).isTrue();
    assertThat(encoder.matches("incorrect-password", hash)).isFalse();
  }

  @Test
  void authenticationManagerUsesConfiguredUsersAndRejectsBadCredentials() {
    var encoder = CONFIG.passwordEncoder();
    var users = CONFIG.userDetailsService(encoder);
    assertThat(users.loadUserByUsername("ajay").getAuthorities())
        .extracting(GrantedAuthority::getAuthority).containsExactly("USER");
    var manager = CONFIG.authenticationManager(users, encoder);
    var authenticated = manager.authenticate(
        UsernamePasswordAuthenticationToken.unauthenticated("admin", "admin123"));
    assertThat(authenticated.isAuthenticated()).isTrue();
    assertThat(authenticated.getAuthorities()).extracting(GrantedAuthority::getAuthority)
        .containsExactlyInAnyOrder("USER", "ADMIN");
    assertThatThrownBy(() -> manager.authenticate(
        UsernamePasswordAuthenticationToken.unauthenticated("admin", "incorrect-password")))
        .isInstanceOf(BadCredentialsException.class);
    assertThatThrownBy(() -> manager.authenticate(
        UsernamePasswordAuthenticationToken.unauthenticated("unknown", "incorrect-password")))
        .isInstanceOf(BadCredentialsException.class);
  }

  private String token(KeyPair keys, String issuer, Instant expiresAt) {
    var claims = JwtClaimsSet.builder().subject("ajay").issuer(issuer)
        .issuedAt(Instant.now().minusSeconds(600)).expiresAt(expiresAt).build();
    return CONFIG.jwtEncoder(keys).encode(JwtEncoderParameters.from(
        JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
  }
}
