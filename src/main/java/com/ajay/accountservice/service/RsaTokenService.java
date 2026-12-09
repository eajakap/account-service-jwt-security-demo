package com.ajay.accountservice.service;

import java.time.Instant;
import com.ajay.accountservice.config.RsaSecurityConfig;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
@Profile("rsa")
public class RsaTokenService {
  private static final long TOKEN_TTL_SECONDS = 900;
  private final AuthenticationManager authenticationManager;
  private final JwtEncoder jwtEncoder;

  public RsaTokenService(AuthenticationManager authenticationManager, JwtEncoder jwtEncoder) {
    this.authenticationManager = authenticationManager;
    this.jwtEncoder = jwtEncoder;
  }

  public IssuedToken login(String username, String password) {
    var authentication = authenticationManager.authenticate(
        UsernamePasswordAuthenticationToken.unauthenticated(username, password));
    Instant now = Instant.now();
    var claims = JwtClaimsSet.builder()
        .issuer(RsaSecurityConfig.ISSUER)
        .subject(authentication.getName())
        .issuedAt(now)
        .expiresAt(now.plusSeconds(TOKEN_TTL_SECONDS))
        .claim("scope", "accounts.read")
        .claim("authorities", authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority).toList())
        .build();
    var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
    String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    return new IssuedToken(token, "Bearer", TOKEN_TTL_SECONDS);
  }

  public record IssuedToken(String accessToken, String tokenType, long expiresIn) {}
}
