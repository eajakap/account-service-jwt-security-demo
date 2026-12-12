package com.ajay.accountservice.controller;

import static com.ajay.accountservice.utils.TestJwksServer.keycloakClaims;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import com.ajay.accountservice.utils.TestJwksServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Keycloak/JWKS unavailable: the token's signature cannot be verified, so the request must
 * not succeed and there is no fallback to HMAC or RSA validation. Uses its own context so the
 * shared test JWKS server is unaffected. The embedded server reproduces the container's error
 * dispatch, which MockMvc does not.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles({"local", "rsa", "keycloak"})
class KeycloakJwksUnavailableTests {
  @Autowired private MockMvc mockMvc;
  @LocalServerPort private int port;

  @DynamicPropertySource
  static void unreachableJwkSetUri(DynamicPropertyRegistry registry) {
    registry.add(TestJwksServer.JWK_SET_URI_PROPERTY, TestJwksServer::unavailableJwkSetUri);
    registry.add(TestJwksServer.OIDC_CLIENT_SECRET_PROPERTY, () -> TestJwksServer.SYNTHETIC_OIDC_CLIENT_SECRET);
  }

  @Test
  void unverifiableTokenIsNeverAcceptedWhenJwksIsUnreachable() throws Exception {
    String token = TestJwksServer.get().sign(keycloakClaims("ajay", "USER", "ADMIN"));
    // Spring Security treats a JWK retrieval failure as an AuthenticationServiceException and
    // rethrows it rather than answering 401; a servlet container turns it into a 500 response.
    Throwable failure = catchThrowable(() -> mockMvc.perform(
        get("/api/accounts").header("Authorization", "Bearer " + token)));
    assertThat(failure).isInstanceOf(AuthenticationServiceException.class);
    assertThat(failure).hasMessageContaining("JWK");

    mockMvc.perform(get("/api/public")).andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
  }

  @Test
  void embeddedServerAnswersUnreachableJwksWith500AndNoAccountData() throws Exception {
    String token = TestJwksServer.get().sign(keycloakClaims("ajay", "USER", "ADMIN"));
    var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/accounts"))
        .header("Authorization", "Bearer " + token).GET().build();

    HttpResponse<String> response = HttpClient.newHttpClient()
        .send(request, HttpResponse.BodyHandlers.ofString());

    assertThat(response.statusCode()).isEqualTo(500);
    assertThat(response.body()).doesNotContain("10001", "10002", "customerId");
  }
}
