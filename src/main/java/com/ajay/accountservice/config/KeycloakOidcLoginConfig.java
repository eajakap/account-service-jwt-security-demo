package com.ajay.accountservice.config;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.security.oauth2.client.OAuth2ClientProperties;
import org.springframework.boot.autoconfigure.security.oauth2.client.OAuth2ClientPropertiesMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * OpenID Connect browser login (OAuth2 client) for the keycloak profile.
 *
 * <p>This chain only matches the login infrastructure and {@code /profile}; it is ordered before
 * the stateless Bearer-token chain in {@link KeycloakSecurityConfig}, which keeps handling
 * {@code /api/**} and every other path unchanged. Browser login needs an HTTP session (to hold
 * the authorization request and the authenticated OIDC user) and therefore keeps Spring
 * Security's default CSRF protection; logout is a CSRF-protected POST. A session created here
 * never authenticates an API request, because the API chain is stateless and accepts only
 * Bearer tokens.
 *
 * <p>Provider endpoints are configured explicitly instead of through issuer discovery, for the
 * same reasons as the resource server: discovery would require Keycloak at startup, and inside
 * Docker the fixed issuer {@code http://localhost:8180/...} points back at the container itself.
 * This class adds what discovery would otherwise supply: the issuer, so the ID token {@code iss}
 * is validated, and the end-session endpoint for RP-initiated logout.
 */
@Configuration
@Profile("keycloak")
public class KeycloakOidcLoginConfig {
  static final String POST_LOGOUT_REDIRECT_URI = "{baseUrl}/login";

  @Bean
  @Order(1)
  SecurityFilterChain oidcLoginSecurityFilterChain(
      HttpSecurity http, ClientRegistrationRepository clientRegistrationRepository) throws Exception {
    var authorizationRequestResolver = new DefaultOAuth2AuthorizationRequestResolver(
        clientRegistrationRepository,
        OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI);
    // PKCE (S256) in addition to the client secret; the Keycloak client also requires it.
    authorizationRequestResolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());

    var logoutSuccessHandler = new OidcClientInitiatedLogoutSuccessHandler(clientRegistrationRepository);
    logoutSuccessHandler.setPostLogoutRedirectUri(POST_LOGOUT_REDIRECT_URI);

    http.securityMatcher("/oauth2/**", "/login/**", "/profile", "/logout")
        .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
        .oauth2Login(login -> login
            .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(authorizationRequestResolver)))
        .logout(logout -> logout.logoutSuccessHandler(logoutSuccessHandler));
    return http.build();
  }

  /**
   * Builds the registration from the standard {@code spring.security.oauth2.client.*} properties
   * and adds the fixed issuer (shared with the resource server) and Keycloak's end-session
   * endpoint, which is browser-facing and therefore derived from the same fixed issuer.
   */
  @Bean
  ClientRegistrationRepository clientRegistrationRepository(
      OAuth2ClientProperties properties,
      @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuerUri) {
    List<ClientRegistration> registrations = new OAuth2ClientPropertiesMapper(properties)
        .asClientRegistrations().values().stream()
        .map(registration -> ClientRegistration.withClientRegistration(registration)
            .issuerUri(issuerUri)
            .providerConfigurationMetadata(Map.of(
                "end_session_endpoint", issuerUri + "/protocol/openid-connect/logout"))
            .build())
        .toList();
    return new InMemoryClientRegistrationRepository(registrations);
  }
}
