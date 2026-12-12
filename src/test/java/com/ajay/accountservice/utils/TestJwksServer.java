package com.ajay.accountservice.utils;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * Test-only stand-in for Keycloak's JWKS endpoint. It publishes the public half of a
 * synthetic RSA key over loopback HTTP so the keycloak profile uses its real, Boot-configured
 * {@code JwtDecoder}, including remote JWK retrieval and signature verification.
 *
 * <p>For OIDC browser-login tests it also stands in for Keycloak's token and userinfo
 * endpoints: a test supplies the response for the next token request, and the server records the
 * last token request so the test can check client authentication and PKCE. A configured response
 * is consumed atomically by exactly one token request; a token request with nothing configured
 * fails. Userinfo claims are bound to the unique access token that exchange issued and are served
 * once, so no response can leak into a later request or test.
 *
 * <p>A single server is started per JVM so cached Spring test contexts never point at a
 * stopped server.
 */
public final class TestJwksServer {
  public static final String ISSUER = "http://localhost:8180/realms/account-demo";
  public static final String AUDIENCE = "account-service";
  public static final String JWK_SET_URI_PROPERTY = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri";
  public static final String OIDC_CLIENT_ID = "account-service-web";
  /** Every keycloak-profile context needs the OIDC client secret; this one is synthetic. */
  public static final String OIDC_CLIENT_SECRET_PROPERTY =
      "spring.security.oauth2.client.registration.keycloak.client-secret";
  public static final String SYNTHETIC_OIDC_CLIENT_SECRET = "synthetic-test-client-secret";
  public static final String SYNTHETIC_ACCESS_TOKEN = "synthetic-oidc-access-token";
  private static final String OIDC_PROVIDER = "spring.security.oauth2.client.provider.keycloak.";
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final TestJwksServer INSTANCE = new TestJwksServer();

  private final RSAKey signingKey = generateKey("test-signing-key");
  private final HttpServer server;
  private final AtomicReference<TokenResponse> nextTokenResponse = new AtomicReference<>();
  private final Map<String, Map<String, Object>> userInfoByAccessToken = new ConcurrentHashMap<>();
  private final AtomicReference<TokenRequest> lastTokenRequest = new AtomicReference<>();

  /** The form body and Authorization header the OIDC client sent to the token endpoint. */
  public record TokenRequest(String authorization, String body) {}

  /** One configured token-endpoint outcome: an OAuth2 error, or an ID token plus userinfo claims. */
  private record TokenResponse(String error, String idToken, Map<String, Object> userInfo) {}

  private TestJwksServer() {
    try {
      server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
    byte[] jwks = new JWKSet(signingKey.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
    server.createContext("/certs", exchange -> {
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, jwks.length);
      try (OutputStream body = exchange.getResponseBody()) {
        body.write(jwks);
      }
    });
    server.createContext("/token", exchange -> {
      lastTokenRequest.set(new TokenRequest(exchange.getRequestHeaders().getFirst("Authorization"),
          new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
      TokenResponse configured = nextTokenResponse.getAndSet(null);
      if (configured == null) {
        sendJson(exchange, 400, Map.of("error", "invalid_request",
            "error_description", "no token response configured for this request"));
        return;
      }
      if (configured.error() != null) {
        sendJson(exchange, 400, Map.of("error", configured.error()));
        return;
      }
      String accessToken = SYNTHETIC_ACCESS_TOKEN + "-" + UUID.randomUUID();
      if (configured.userInfo() != null) {
        userInfoByAccessToken.put(accessToken, configured.userInfo());
      }
      var response = new LinkedHashMap<String, Object>();
      response.put("access_token", accessToken);
      response.put("token_type", "Bearer");
      response.put("expires_in", 300);
      response.put("scope", "openid profile email");
      if (configured.idToken() != null) {
        response.put("id_token", configured.idToken());
      }
      sendJson(exchange, 200, response);
    });
    server.createContext("/userinfo", exchange -> {
      String authorization = exchange.getRequestHeaders().getFirst("Authorization");
      Map<String, Object> userInfo = authorization == null || !authorization.startsWith("Bearer ")
          ? null : userInfoByAccessToken.remove(authorization.substring("Bearer ".length()));
      if (userInfo == null) {
        sendJson(exchange, 401, Map.of("error", "invalid_token"));
        return;
      }
      sendJson(exchange, 200, userInfo);
    });
    server.start();
  }

  private static void sendJson(HttpExchange exchange, int status, Object value) throws IOException {
    byte[] json = JSON.writeValueAsBytes(value);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, json.length);
    try (OutputStream body = exchange.getResponseBody()) {
      body.write(json);
    }
  }

  /** Points the OIDC client's back-channel endpoints (token, JWKS, userinfo) at this server. */
  public void registerOidcProvider(DynamicPropertyRegistry registry) {
    String base = "http://127.0.0.1:" + server.getAddress().getPort();
    registry.add(OIDC_PROVIDER + "token-uri", () -> base + "/token");
    registry.add(OIDC_PROVIDER + "jwk-set-uri", () -> base + "/certs");
    registry.add(OIDC_PROVIDER + "user-info-uri", () -> base + "/userinfo");
  }

  /**
   * Sets the ID token and userinfo claims returned by the next authorization-code exchange only. A
   * null ID token omits {@code id_token} from the token response.
   */
  public void respondToNextTokenRequest(String idToken, Map<String, Object> userInfo) {
    configureNextTokenResponse(new TokenResponse(null, idToken, userInfo));
  }

  /** Makes the next authorization-code exchange only fail with HTTP 400 and the given OAuth2 error. */
  public void failNextTokenRequest(String error) {
    configureNextTokenResponse(new TokenResponse(error, null, null));
  }

  private void configureNextTokenResponse(TokenResponse response) {
    lastTokenRequest.set(null);
    nextTokenResponse.set(response);
  }

  /** Clears all OIDC per-login state: pending token response, issued userinfo, and recorded request. */
  public void resetOidcState() {
    nextTokenResponse.set(null);
    userInfoByAccessToken.clear();
    lastTokenRequest.set(null);
  }

  public TokenRequest lastTokenRequest() {
    return lastTokenRequest.get();
  }

  public static TestJwksServer get() {
    return INSTANCE;
  }

  public String jwkSetUri() {
    return "http://127.0.0.1:" + server.getAddress().getPort() + "/certs";
  }

  /** A loopback URI on which nothing is listening, for JWKS-unavailable tests. */
  public static String unavailableJwkSetUri() {
    try (var socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
      return "http://127.0.0.1:" + socket.getLocalPort() + "/certs";
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
  }

  public RSAKey signingKey() {
    return signingKey;
  }

  public static RSAKey generateKey(String keyId) {
    try {
      return new RSAKeyGenerator(2048).keyID(keyId).keyUse(KeyUse.SIGNATURE)
          .algorithm(JWSAlgorithm.RS256).generate();
    } catch (JOSEException exception) {
      throw new IllegalStateException(exception);
    }
  }

  /** Keycloak-shaped access-token claims for the given business customer id (omitted when null). */
  public static Map<String, Object> keycloakClaims(String customerId, String... realmRoles) {
    long now = Instant.now().getEpochSecond();
    var claims = new LinkedHashMap<String, Object>();
    claims.put("iss", ISSUER);
    claims.put("sub", UUID.randomUUID().toString());
    claims.put("aud", AUDIENCE);
    claims.put("azp", "account-service-cli");
    claims.put("typ", "Bearer");
    claims.put("iat", now);
    claims.put("exp", now + 300);
    claims.put("scope", "openid accounts.read email profile");
    claims.put("realm_access", Map.of("roles", List.of(realmRoles)));
    if (customerId != null) {
      claims.put("preferred_username", customerId);
      claims.put("customer_id", customerId);
    }
    return claims;
  }

  public String sign(Map<String, Object> claims) {
    return sign(signingKey, claims);
  }

  /** Signs the exact JSON claims (so claim shapes such as a string {@code aud} are preserved). */
  public static String sign(RSAKey key, Map<String, Object> claims) {
    try {
      var header = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID())
          .type(JOSEObjectType.JWT).build();
      var jws = new JWSObject(header, new Payload(JSON.writeValueAsString(claims)));
      jws.sign(new RSASSASigner(key));
      return jws.serialize();
    } catch (JOSEException | JsonProcessingException exception) {
      throw new IllegalStateException(exception);
    }
  }
}
