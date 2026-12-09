package com.ajay.accountservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

@ExtendWith(MockitoExtension.class)
class TokenServiceTest {
  @Mock private JwtEncoder encoder;

  @ParameterizedTest
  @ValueSource(strings = {"ajay", "john"})
  void buildsHmacClaimsUsingConfiguredIssuerAndLifetime(String username) {
    when(encoder.encode(any())).thenReturn(
        Jwt.withTokenValue("synthetic-token").header("alg", "HS256").subject(username).build());
    var service = new TokenService(encoder, "test-issuer", 120);

    var response = service.createToken(username);

    assertThat(response.accessToken()).isEqualTo("synthetic-token");
    assertThat(response.expiresIn()).isEqualTo(120);
    var parameters = ArgumentCaptor.forClass(JwtEncoderParameters.class);
    verify(encoder).encode(parameters.capture());
    var claims = parameters.getValue().getClaims();
    assertThat(parameters.getValue().getJwsHeader().getAlgorithm()).isEqualTo(MacAlgorithm.HS256);
    assertThat(claims.getSubject()).isEqualTo(username);
    assertThat(claims.getClaimAsString("iss")).isEqualTo("test-issuer");
    assertThat(claims.getClaimAsString("scope")).isEqualTo("accounts.read");
    assertThat(claims.getExpiresAt()).isEqualTo(claims.getIssuedAt().plusSeconds(120));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"unknown", "AJAY", " "})
  void rejectsUnsupportedSubjectsBeforeEncoding(String username) {
    var service = new TokenService(encoder, "test-issuer", 900);
    assertThatIllegalArgumentException().isThrownBy(() -> service.createToken(username))
        .withMessage("Unknown sample user");
    verifyNoInteractions(encoder);
  }
}
