package com.ajay.accountservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import com.ajay.accountservice.config.RsaSecurityConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

@ExtendWith(MockitoExtension.class)
class RsaTokenServiceTest {
  @Mock private AuthenticationManager authenticationManager;
  @Mock private JwtEncoder encoder;

  @Test
  void buildsClaimsFromAuthenticatedIdentityAndAuthorities() {
    var authenticated = UsernamePasswordAuthenticationToken.authenticated(
        "canonical-user", null, List.of(new SimpleGrantedAuthority("USER")));
    when(authenticationManager.authenticate(any())).thenReturn(authenticated);
    when(encoder.encode(any())).thenReturn(
        Jwt.withTokenValue("synthetic-token").header("alg", "RS256").subject("canonical-user").build());
    var service = new RsaTokenService(authenticationManager, encoder);

    var response = service.login("submitted-user", "synthetic-password");

    var credentials = ArgumentCaptor.forClass(Authentication.class);
    verify(authenticationManager).authenticate(credentials.capture());
    assertThat(credentials.getValue().getName()).isEqualTo("submitted-user");
    assertThat(credentials.getValue().getCredentials()).isEqualTo("synthetic-password");
    assertThat(credentials.getValue().isAuthenticated()).isFalse();
    var parameters = ArgumentCaptor.forClass(JwtEncoderParameters.class);
    verify(encoder).encode(parameters.capture());
    var claims = parameters.getValue().getClaims();
    assertThat(parameters.getValue().getJwsHeader().getAlgorithm()).isEqualTo(SignatureAlgorithm.RS256);
    assertThat(claims.getSubject()).isEqualTo("canonical-user");
    assertThat(claims.getClaimAsString("iss")).isEqualTo(RsaSecurityConfig.ISSUER);
    assertThat(claims.getClaimAsString("scope")).isEqualTo("accounts.read");
    assertThat(claims.getClaimAsStringList("authorities")).containsExactly("USER");
    assertThat(claims.getExpiresAt()).isEqualTo(claims.getIssuedAt().plusSeconds(900));
    assertThat(response.accessToken()).isEqualTo("synthetic-token");
    assertThat(response.tokenType()).isEqualTo("Bearer");
    assertThat(response.expiresIn()).isEqualTo(900);
  }

  @Test
  void failedAuthenticationNeverIssuesToken() {
    when(authenticationManager.authenticate(any()))
        .thenThrow(new BadCredentialsException("Rejected"));
    var service = new RsaTokenService(authenticationManager, encoder);

    assertThatThrownBy(() -> service.login("user", "synthetic-password"))
        .isInstanceOf(BadCredentialsException.class);
    verifyNoInteractions(encoder);
  }
}
