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
import com.sun.net.httpserver.HttpServer;

/**
 * Test-only stand-in for Keycloak's JWKS endpoint. It publishes the public half of a
 * synthetic RSA key over loopback HTTP so the keycloak profile uses its real, Boot-configured
 * {@code JwtDecoder}, including remote JWK retrieval and signature verification.
 *
 * <p>A single server is started per JVM so cached Spring test contexts never point at a
 * stopped server.
 */
public final class TestJwksServer {
  public static final String ISSUER = "http://localhost:8180/realms/account-demo";
  public static final String AUDIENCE = "account-service";
  public static final String JWK_SET_URI_PROPERTY = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri";
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final TestJwksServer INSTANCE = new TestJwksServer();

  private final RSAKey signingKey = generateKey("test-signing-key");
  private final HttpServer server;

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
    server.start();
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
