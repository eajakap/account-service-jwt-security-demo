package com.ajay.accountservice.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;

class SecurityConfigTest {
  private final SecurityConfig config = new SecurityConfig();
  private static final String KEY = "synthetic-test-key-012345678901234";

  @Test
  void encoderAndDecoderUseSameHmacKey() {
    String token = token(Instant.now().plusSeconds(300));
    var jwt = config.jwtDecoder(KEY).decode(token);
    assertThat(jwt.getSubject()).isEqualTo("ajay");
    assertThat(jwt.getHeaders().get("alg")).isEqualTo("HS256");
  }

  @Test
  void differentSharedKeyRejectsSignature() {
    String token = token(Instant.now().plusSeconds(300));
    var decoder = config.jwtDecoder("different-test-key-01234567890123");
    assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
  }

  @Test
  void expiredTokenIsRejected() {
    String token = token(Instant.now().minusSeconds(300));
    var decoder = config.jwtDecoder(KEY);
    assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
  }

  private String token(Instant expiresAt) {
    var claims = JwtClaimsSet.builder().subject("ajay")
        .issuedAt(Instant.now().minusSeconds(600)).expiresAt(expiresAt).build();
    return config.jwtEncoder(KEY).encode(JwtEncoderParameters.from(
        JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
  }
}
