package com.ajay.accountservice.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Resource-server security for access tokens issued by an external Keycloak realm.
 *
 * <p>The {@code JwtDecoder} is created by Spring Boot from {@code application-keycloak.yml}
 * (JWK set URI, issuer, and audience). This class adds the required-{@code exp} and
 * {@code customer_id} validators, which Boot applies to that decoder only, and maps the verified
 * {@code customer_id} claim to the authentication name used for account ownership.
 *
 * <p>Its stateless Bearer-token chain handles every request not matched by the OIDC browser-login
 * chain in {@link KeycloakOidcLoginConfig}, which is ordered first.
 */
@Configuration
@Profile("keycloak")
public class KeycloakSecurityConfig {
  public static final String CUSTOMER_ID_CLAIM = "customer_id";
  static final Set<String> MAPPED_REALM_ROLES = Set.of("USER", "ADMIN");
  private static final Pattern CUSTOMER_ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,64}");

  @Bean
  @Order(2)
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter) throws Exception {
    http.csrf(csrf -> csrf.disable())
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
            .requestMatchers("/api/public", "/actuator/health").permitAll()
            .requestMatchers("/auth/login", "/api/auth/token").denyAll()
            .requestMatchers("/api/admin").hasAuthority("ADMIN")
            .requestMatchers("/api/accounts/**").hasAuthority("SCOPE_accounts.read")
            .anyRequest().authenticated())
        .oauth2ResourceServer(oauth2 -> oauth2
            .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
    return http.build();
  }

  @Bean
  Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter() {
    var scopes = new JwtGrantedAuthoritiesConverter();
    var converter = new JwtAuthenticationConverter();
    converter.setPrincipalClaimName(CUSTOMER_ID_CLAIM);
    converter.setJwtGrantedAuthoritiesConverter(jwt -> {
      var authorities = new ArrayList<GrantedAuthority>(scopes.convert(jwt));
      authorities.addAll(realmRoleAuthorities(jwt));
      return authorities;
    });
    return converter;
  }

  /** Spring Boot adds every {@code OAuth2TokenValidator<Jwt>} bean to its auto-configured decoder. */
  @Bean
  OAuth2TokenValidator<Jwt> customerIdValidator() {
    return new JwtClaimValidator<Object>(CUSTOMER_ID_CLAIM, KeycloakSecurityConfig::isValidCustomerId);
  }

  /**
   * Requires an {@code exp} claim. Spring's default timestamp validator checks {@code exp} and
   * {@code nbf} (with 60 seconds of clock skew) only when they are present; this makes expiration
   * mandatory without changing those checks or requiring {@code nbf}.
   */
  @Bean
  OAuth2TokenValidator<Jwt> expirationRequiredValidator() {
    return new JwtClaimValidator<Object>(JwtClaimNames.EXP, Objects::nonNull);
  }

  static boolean isValidCustomerId(Object value) {
    return value instanceof String customerId && CUSTOMER_ID_PATTERN.matcher(customerId).matches();
  }

  static List<GrantedAuthority> realmRoleAuthorities(Jwt jwt) {
    if (!(jwt.getClaims().get("realm_access") instanceof Map<?, ?> realmAccess)
        || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
      return List.of();
    }
    return roles.stream()
        .filter(role -> role instanceof String name && MAPPED_REALM_ROLES.contains(name))
        .map(String.class::cast)
        .distinct()
        .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(role))
        .toList();
  }
}
