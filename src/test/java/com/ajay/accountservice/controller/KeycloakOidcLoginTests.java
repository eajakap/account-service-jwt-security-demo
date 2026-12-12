package com.ajay.accountservice.controller;

import static com.ajay.accountservice.utils.TestJwksServer.ISSUER;
import static com.ajay.accountservice.utils.TestJwksServer.OIDC_CLIENT_ID;
import static com.ajay.accountservice.utils.TestJwksServer.SYNTHETIC_ACCESS_TOKEN;
import static com.ajay.accountservice.utils.TestJwksServer.SYNTHETIC_OIDC_CLIENT_SECRET;
import static com.ajay.accountservice.utils.TestJwksServer.keycloakClaims;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.stream.Stream;
import com.ajay.accountservice.utils.TestJwksServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.WebAttributes;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * OIDC browser login (Authorization Code + PKCE) in the keycloak profile, without Docker or a
 * running Keycloak. {@link TestJwksServer} stands in for Keycloak's token, userinfo, and JWKS
 * endpoints; ID tokens carry real RS256 signatures and are validated by Spring Security's
 * production OIDC client (signature, issuer, audience, timestamps, nonce). The authorization
 * and end-session endpoints are only asserted as redirects, as a browser would follow them.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("keycloak")
@ExtendWith(OutputCaptureExtension.class)
class KeycloakOidcLoginTests {
  private static final TestJwksServer KEYCLOAK = TestJwksServer.get();
  private static final String AUTHORIZATION_ENDPOINT = ISSUER + "/protocol/openid-connect/auth";
  private static final String END_SESSION_ENDPOINT = ISSUER + "/protocol/openid-connect/logout";
  private static final String REDIRECT_URI = "http://localhost/login/oauth2/code/keycloak";
  private static final String SUBJECT = "6f1c2c1e-1111-4000-8000-000000000001";

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @DynamicPropertySource
  static void keycloak(DynamicPropertyRegistry registry) {
    registry.add(TestJwksServer.JWK_SET_URI_PROPERTY, KEYCLOAK::jwkSetUri);
    registry.add(TestJwksServer.OIDC_CLIENT_SECRET_PROPERTY, () -> SYNTHETIC_OIDC_CLIENT_SECRET);
    KEYCLOAK.registerOidcProvider(registry);
  }

  @BeforeEach
  void resetKeycloakStandIn() {
    KEYCLOAK.resetOidcState();
  }

  @Test
  void unauthenticatedBrowserRequestToProfileStartsTheLoginFlow() throws Exception {
    mockMvc.perform(get("/profile"))
        .andExpect(status().isFound())
        .andExpect(redirectedUrlPattern("**/oauth2/authorization/keycloak"));
  }

  @Test
  void authorizationRequestUsesAuthorizationCodeWithPkceStateAndNonce() throws Exception {
    var redirect = startLogin(new MockHttpSession());

    assertThat(redirect.location()).startsWith(AUTHORIZATION_ENDPOINT + "?")
        .doesNotContain(SYNTHETIC_OIDC_CLIENT_SECRET);
    assertThat(redirect.params())
        .containsEntry("response_type", "code")
        .containsEntry("client_id", OIDC_CLIENT_ID)
        .containsEntry("scope", "openid profile email")
        .containsEntry("redirect_uri", REDIRECT_URI)
        .containsEntry("code_challenge_method", "S256")
        .containsKeys("state", "nonce", "code_challenge")
        .doesNotContainKey("client_secret");
  }

  @Test
  void successfulLoginAuthenticatesOidcUserAndProfileExposesOnlyIdentityClaims() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    String idToken = KEYCLOAK.sign(idTokenClaims(redirect.params().get("nonce")));
    KEYCLOAK.respondToNextTokenRequest(idToken, userInfo());

    MvcResult callback = completeLogin(session, redirect.params().get("state"))
        .andExpect(status().isFound()).andReturn();
    assertThat(callback.getResponse().getRedirectedUrl()).startsWith("http://localhost/profile");

    // Code exchange: confidential client authentication plus the PKCE verifier for the challenge.
    var tokenRequest = KEYCLOAK.lastTokenRequest();
    assertThat(tokenRequest.authorization()).isEqualTo("Basic " + Base64.getEncoder().encodeToString(
        (OIDC_CLIENT_ID + ":" + SYNTHETIC_OIDC_CLIENT_SECRET).getBytes(StandardCharsets.UTF_8)));
    var form = parseQuery(tokenRequest.body());
    assertThat(form).containsEntry("grant_type", "authorization_code")
        .containsEntry("code", "synthetic-code")
        .containsEntry("redirect_uri", REDIRECT_URI)
        .doesNotContainKey("client_secret");
    assertThat(s256(form.get("code_verifier"))).isEqualTo(redirect.params().get("code_challenge"));

    String profile = mockMvc.perform(get("/profile").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.subject").value(SUBJECT))
        .andExpect(jsonPath("$.preferredUsername").value("ajay"))
        .andExpect(jsonPath("$.email").value("ajay@example.test"))
        .andExpect(jsonPath("$.givenName").value("Ajay"))
        .andExpect(jsonPath("$.familyName").value("Demo"))
        .andReturn().getResponse().getContentAsString();
    assertThat(objectMapper.readTree(profile).fieldNames()).toIterable().containsExactlyInAnyOrder(
        "subject", "preferredUsername", "email", "givenName", "familyName");
    assertThat(profile).doesNotContain(idToken, SYNTHETIC_ACCESS_TOKEN, SYNTHETIC_OIDC_CLIENT_SECRET);
  }

  @Test
  void browserSessionNeverAuthenticatesTheBearerApi() throws Exception {
    var session = loggedInSession();
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isOk());

    mockMvc.perform(get("/api/accounts").session(session)).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts/10001").session(session)).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/admin").session(session)).andExpect(status().isUnauthorized());
  }

  @Test
  void logoutRequiresCsrfAndRedirectsToKeycloakEndSessionWithIdTokenHint() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    String idToken = KEYCLOAK.sign(idTokenClaims(redirect.params().get("nonce")));
    KEYCLOAK.respondToNextTokenRequest(idToken, userInfo());
    completeLogin(session, redirect.params().get("state")).andExpect(status().isFound());

    mockMvc.perform(post("/logout").session(session)).andExpect(status().isForbidden());
    assertThat(session.isInvalid()).isFalse();

    String endSession = mockMvc.perform(post("/logout").session(session).with(csrf()))
        .andExpect(status().isFound())
        .andReturn().getResponse().getRedirectedUrl();
    assertThat(endSession).startsWith(END_SESSION_ENDPOINT + "?");
    assertThat(parseQuery(endSession.substring(endSession.indexOf('?') + 1)))
        .containsEntry("id_token_hint", idToken)
        .containsEntry("post_logout_redirect_uri", "http://localhost/login");
    assertThat(session.isInvalid()).isTrue();

    mockMvc.perform(get("/profile")).andExpect(status().isFound())
        .andExpect(redirectedUrlPattern("**/oauth2/authorization/keycloak"));
    mockMvc.perform(get("/login"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("/oauth2/authorization/keycloak")));
  }

  /** SEC-001: the logout redirect carries the ID token; no OIDC secret may reach the log output. */
  @Test
  void loginAndLogoutNeverWriteTokensCodesOrSecretsToTheLog(CapturedOutput output) throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    String idToken = KEYCLOAK.sign(idTokenClaims(redirect.params().get("nonce")));
    KEYCLOAK.respondToNextTokenRequest(idToken, userInfo());
    completeLogin(session, redirect.params().get("state")).andExpect(status().isFound());
    String codeVerifier = parseQuery(KEYCLOAK.lastTokenRequest().body()).get("code_verifier");
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isOk());
    String endSession = mockMvc.perform(post("/logout").session(session).with(csrf()))
        .andExpect(status().isFound()).andReturn().getResponse().getRedirectedUrl();
    assertThat(endSession).as("logout still sends the ID token to Keycloak").contains(idToken);

    String log = output.getAll();
    assertThat(log).as("Spring Security DEBUG output is captured").contains("Securing POST /logout");
    // Report only which value leaked, never the captured log itself.
    for (var secret : Map.of("ID token", idToken, "ID token signature", idToken.substring(idToken.lastIndexOf('.') + 1),
        "id_token_hint parameter", "id_token_hint", "access token", SYNTHETIC_ACCESS_TOKEN,
        "client secret", SYNTHETIC_OIDC_CLIENT_SECRET, "authorization code", "synthetic-code",
        "PKCE code verifier", codeVerifier).entrySet()) {
      assertThat(log.contains(secret.getValue())).as("%s appears in the log", secret.getKey()).isFalse();
    }
  }

  static Stream<Arguments> invalidIdTokenClaims() {
    long now = Instant.now().getEpochSecond();
    return Stream.of(
        Arguments.of("wrong nonce", "nonce", "replayed-nonce", "invalid_nonce", null),
        Arguments.of("missing nonce", "nonce", null, "invalid_nonce", null),
        Arguments.of("wrong issuer", "iss", "http://localhost:8180/realms/other-realm", "invalid_id_token", null),
        Arguments.of("Docker-internal issuer", "iss", "http://keycloak:8080/realms/account-demo", "invalid_id_token", null),
        Arguments.of("missing issuer", "iss", null, "invalid_id_token", null),
        Arguments.of("API audience instead of web client", "aud", "account-service", "invalid_id_token", null),
        Arguments.of("missing audience", "aud", null, "invalid_id_token", null),
        Arguments.of("multiple audiences without azp", "azp", null, "invalid_id_token",
            List.of(OIDC_CLIENT_ID, "account-service")),
        Arguments.of("azp names another client", "azp", "account-service-cli", "invalid_id_token",
            List.of(OIDC_CLIENT_ID, "account-service")),
        Arguments.of("missing subject", "sub", null, "invalid_id_token", null),
        Arguments.of("expired beyond clock skew", "exp", now - 120, "invalid_id_token", null),
        Arguments.of("missing expiration", "exp", null, "invalid_id_token", null),
        Arguments.of("missing issued-at", "iat", null, "invalid_id_token", null),
        Arguments.of("issued in the future beyond clock skew", "iat", now + 120, "invalid_id_token", null));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidIdTokenClaims")
  void invalidIdTokenFailsLoginWithoutAuthenticating(String description, String claim, Object value,
      String expectedError, List<String> audiences) throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    var claims = idTokenClaims(redirect.params().get("nonce"));
    if (audiences != null) {
      claims.put("aud", audiences);
    }
    if (value == null) {
      claims.remove(claim);
    } else {
      claims.put(claim, value);
    }
    KEYCLOAK.respondToNextTokenRequest(KEYCLOAK.sign(claims), userInfo());

    completeLogin(session, redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));
    assertThat(loginErrorCode(session)).isEqualTo(expectedError);
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isFound())
        .andExpect(redirectedUrlPattern("**/oauth2/authorization/keycloak"));
  }

  static Stream<Arguments> forgedAlgorithmIdTokens() {
    return Stream.of(
        Arguments.of("unsigned (alg none)", "none"),
        Arguments.of("HS256 keyed with the client secret", "HS256"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("forgedAlgorithmIdTokens")
  void idTokenNotSignedWithKeycloaksRsaKeyFailsLogin(String description, String algorithm) throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    var claims = idTokenClaims(redirect.params().get("nonce"));
    KEYCLOAK.respondToNextTokenRequest(forgeIdToken(algorithm, claims), userInfo());

    completeLogin(session, redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));
    assertThat(loginErrorCode(session)).isEqualTo("invalid_id_token");
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isFound());
  }

  @Test
  void tokenResponseWithoutIdTokenFailsLogin() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    KEYCLOAK.respondToNextTokenRequest(null, userInfo());

    completeLogin(session, redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));
    assertThat(loginErrorCode(session)).isEqualTo("invalid_id_token");
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isFound());
  }

  @Test
  void userInfoForAnotherSubjectFailsLogin() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    var otherUser = userInfo();
    otherUser.put("sub", "6f1c2c1e-2222-4000-8000-000000000002");
    KEYCLOAK.respondToNextTokenRequest(KEYCLOAK.sign(idTokenClaims(redirect.params().get("nonce"))), otherUser);

    completeLogin(session, redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));
    assertThat(loginErrorCode(session)).isEqualTo("invalid_user_info_response");
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isFound());
  }

  @Test
  void tokenEndpointErrorFailsLogin() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    KEYCLOAK.failNextTokenRequest("invalid_grant");

    completeLogin(session, redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));
    assertThat(KEYCLOAK.lastTokenRequest()).as("code exchange attempted").isNotNull();
    assertThat(loginErrorCode(session)).isEqualTo("invalid_grant");
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isFound());
  }

  @Test
  void configuredTokenResponseServesExactlyOneLogin() throws Exception {
    loggedInSession();

    var session = new MockHttpSession();
    var redirect = startLogin(session);
    completeLogin(session, redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));

    assertThat(KEYCLOAK.lastTokenRequest()).as("code exchange attempted").isNotNull();
    assertThat(loginErrorCode(session)).as("previous ID token not reused").isEqualTo("invalid_request");
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isFound());
  }

  @Test
  void authorizationErrorResponseFailsLoginWithoutCodeExchange() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    KEYCLOAK.respondToNextTokenRequest(KEYCLOAK.sign(idTokenClaims(redirect.params().get("nonce"))), userInfo());

    mockMvc.perform(get("/login/oauth2/code/keycloak").session(session)
            .param("error", "access_denied").param("state", redirect.params().get("state")))
        .andExpect(redirectedUrl("/login?error"));
    assertThat(loginErrorCode(session)).isEqualTo("access_denied");
    assertThat(KEYCLOAK.lastTokenRequest()).isNull();
  }

  @Test
  void authorizationResponseCannotBeReplayedAfterSuccessfulLogin() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    String nonce = redirect.params().get("nonce");
    KEYCLOAK.respondToNextTokenRequest(KEYCLOAK.sign(idTokenClaims(nonce)), userInfo());
    completeLogin(session, redirect.params().get("state")).andExpect(status().isFound())
        .andExpect(redirectedUrlPattern("http://localhost/profile*"));

    KEYCLOAK.respondToNextTokenRequest(KEYCLOAK.sign(idTokenClaims(nonce)), userInfo());
    completeLogin(session, redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));
    assertThat(loginErrorCode(session)).isEqualTo("authorization_request_not_found");
    assertThat(KEYCLOAK.lastTokenRequest()).as("no second code exchange").isNull();
  }

  @Test
  void successfulLoginRotatesTheSessionIdAgainstFixation() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    String preLoginSessionId = session.getId();
    KEYCLOAK.respondToNextTokenRequest(KEYCLOAK.sign(idTokenClaims(redirect.params().get("nonce"))), userInfo());

    completeLogin(session, redirect.params().get("state")).andExpect(status().isFound());

    assertThat(session.getId()).isNotEqualTo(preLoginSessionId);
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isOk());
  }

  @Test
  void eachAuthorizationRequestUsesFreshStateNonceAndPkceChallengeAndKeepsTheVerifierPrivate()
      throws Exception {
    var first = startLogin(new MockHttpSession()).params();
    var second = startLogin(new MockHttpSession()).params();

    for (String parameter : List.of("state", "nonce", "code_challenge")) {
      assertThat(first.get(parameter)).as(parameter).isNotBlank().isNotEqualTo(second.get(parameter));
    }
    assertThat(new HashSet<>(first.keySet())).doesNotContain("code_verifier", "client_secret");
  }

  @Test
  void getLogoutOnlyShowsACsrfProtectedConfirmationAndKeepsTheSession() throws Exception {
    var session = loggedInSession();

    mockMvc.perform(get("/logout").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("action=\"/logout\"")))
        .andExpect(content().string(containsString("name=\"_csrf\"")));

    assertThat(session.isInvalid()).isFalse();
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isOk());
  }

  @Test
  void idTokenWithUntrustedSignatureFailsLogin() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    var sameKidDifferentKey = TestJwksServer.generateKey(KEYCLOAK.signingKey().getKeyID());
    KEYCLOAK.respondToNextTokenRequest(
        TestJwksServer.sign(sameKidDifferentKey, idTokenClaims(redirect.params().get("nonce"))), userInfo());

    completeLogin(session, redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));
    assertThat(loginErrorCode(session)).isEqualTo("invalid_id_token");
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isFound());
  }

  @Test
  void callbackWithUnknownStateIsRejectedBeforeAnyCodeExchange() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    KEYCLOAK.respondToNextTokenRequest(KEYCLOAK.sign(idTokenClaims(redirect.params().get("nonce"))), userInfo());

    completeLogin(session, "forged-state").andExpect(redirectedUrl("/login?error"));
    assertThat(loginErrorCode(session)).isEqualTo("authorization_request_not_found");
    completeLogin(new MockHttpSession(), redirect.params().get("state")).andExpect(redirectedUrl("/login?error"));
    assertThat(KEYCLOAK.lastTokenRequest()).isNull();
  }

  @Test
  void browserLoginChainIgnoresBearerTokensWhileTheApiStillRequiresThem() throws Exception {
    String bearer = KEYCLOAK.sign(keycloakClaims("ajay", "USER"));

    mockMvc.perform(get("/profile").header("Authorization", "Bearer " + bearer))
        .andExpect(status().isFound())
        .andExpect(redirectedUrlPattern("**/oauth2/authorization/keycloak"));

    MvcResult api = mockMvc.perform(get("/api/accounts").header("Authorization", "Bearer " + bearer))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2)).andReturn();
    assertThat(api.getRequest().getSession(false)).as("API stays stateless").isNull();
    mockMvc.perform(get("/api/accounts/20001").header("Authorization", "Bearer " + bearer))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
  }

  @Test
  void profileReturnsNullForIdentityClaimsTheUserDoesNotHave() throws Exception {
    mockMvc.perform(get("/profile").with(oidcLogin().idToken(token -> token.subject(SUBJECT)
            .claim("preferred_username", "john"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.subject").value(SUBJECT))
        .andExpect(jsonPath("$.preferredUsername").value("john"))
        .andExpect(jsonPath("$.email").doesNotExist());
  }

  private record AuthorizationRedirect(String location, Map<String, String> params) {}

  /** Browser steps 1-2: request /profile, follow the redirect to the authorization endpoint. */
  private AuthorizationRedirect startLogin(MockHttpSession session) throws Exception {
    mockMvc.perform(get("/profile").session(session)).andExpect(status().isFound());
    String location = mockMvc.perform(get("/oauth2/authorization/keycloak").session(session))
        .andExpect(status().isFound())
        .andReturn().getResponse().getRedirectedUrl();
    return new AuthorizationRedirect(location, parseQuery(location.substring(location.indexOf('?') + 1)));
  }

  /** Browser step 3: Keycloak redirects back with the authorization code and state. */
  private ResultActions completeLogin(MockHttpSession session, String state)
      throws Exception {
    return mockMvc.perform(get("/login/oauth2/code/keycloak")
        .param("code", "synthetic-code").param("state", state).session(session));
  }

  private MockHttpSession loggedInSession() throws Exception {
    var session = new MockHttpSession();
    var redirect = startLogin(session);
    KEYCLOAK.respondToNextTokenRequest(KEYCLOAK.sign(idTokenClaims(redirect.params().get("nonce"))), userInfo());
    completeLogin(session, redirect.params().get("state")).andExpect(status().isFound());
    return session;
  }

  /** Keycloak-shaped ID token claims for the web client and the given authorization-request nonce. */
  private static Map<String, Object> idTokenClaims(String nonce) {
    long now = Instant.now().getEpochSecond();
    var claims = new LinkedHashMap<String, Object>();
    claims.put("iss", ISSUER);
    claims.put("sub", SUBJECT);
    claims.put("aud", OIDC_CLIENT_ID);
    claims.put("azp", OIDC_CLIENT_ID);
    claims.put("typ", "ID");
    claims.put("iat", now);
    claims.put("exp", now + 300);
    claims.put("auth_time", now);
    claims.put("nonce", nonce);
    claims.putAll(userInfo());
    return claims;
  }

  private static Map<String, Object> userInfo() {
    var claims = new LinkedHashMap<String, Object>();
    claims.put("sub", SUBJECT);
    claims.put("preferred_username", "ajay");
    claims.put("email", "ajay@example.test");
    claims.put("email_verified", true);
    claims.put("given_name", "Ajay");
    claims.put("family_name", "Demo");
    return claims;
  }

  /** The OAuth2 error code of the failed login, stored in the session by the failure handler. */
  private static String loginErrorCode(MockHttpSession session) {
    Object failure = session.getAttribute(WebAttributes.AUTHENTICATION_EXCEPTION);
    assertThat(failure).isInstanceOf(OAuth2AuthenticationException.class);
    return ((OAuth2AuthenticationException) failure).getError().getErrorCode();
  }

  /** An ID token with Keycloak-shaped claims that is not signed by Keycloak's RSA key. */
  private String forgeIdToken(String algorithm, Map<String, Object> claims) throws Exception {
    var encoder = Base64.getUrlEncoder().withoutPadding();
    String header = encoder.encodeToString(objectMapper.writeValueAsBytes(Map.of("alg", algorithm, "typ", "JWT")));
    String signingInput = header + "." + encoder.encodeToString(objectMapper.writeValueAsBytes(claims));
    if ("none".equals(algorithm)) {
      return signingInput + ".";
    }
    Mac hmac = Mac.getInstance("HmacSHA256");
    hmac.init(new SecretKeySpec(SYNTHETIC_OIDC_CLIENT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    return signingInput + "." + encoder.encodeToString(hmac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII)));
  }

  private static Map<String, String> parseQuery(String query) {
    var values = new LinkedHashMap<String, String>();
    for (String pair : query.split("&")) {
      String[] parts = pair.split("=", 2);
      values.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
          parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "");
    }
    return values;
  }

  private static String s256(String codeVerifier) throws Exception {
    byte[] digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  }
}
