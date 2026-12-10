package com.ajay.accountservice.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
@Profile("local & !rsa & !keycloak")
public class TokenService {
  private static final Map<String, String> SAMPLE_USERS = Map.of(
      "ajay", "ajay",
      "john", "john");

  private final JwtEncoder jwtEncoder;
  private final String issuer;
  private final long tokenTtlSeconds;

  public TokenService(
      JwtEncoder jwtEncoder,
      @Value("${security.jwt.issuer}") String issuer,
      @Value("${security.jwt.token-ttl-seconds}") long tokenTtlSeconds) {
    this.jwtEncoder = jwtEncoder;
    this.issuer = issuer;
    this.tokenTtlSeconds = tokenTtlSeconds;
  }

  public IssuedToken createToken(String username) {
    String subject = username == null ? null : SAMPLE_USERS.get(username);
    if (subject == null) {
      throw new IllegalArgumentException("Unknown sample user");
    }

    Instant issuedAt = Instant.now();
    JwtClaimsSet claims = JwtClaimsSet.builder()
        .issuer(issuer)
        .subject(subject)
        .issuedAt(issuedAt)
        .expiresAt(issuedAt.plus(tokenTtlSeconds, ChronoUnit.SECONDS))
        .claim("scope", "accounts.read")
        .build();

    String token = jwtEncoder.encode(
        JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    return new IssuedToken(token, tokenTtlSeconds);
  }

  public record IssuedToken(String accessToken, long expiresIn) {}
}
