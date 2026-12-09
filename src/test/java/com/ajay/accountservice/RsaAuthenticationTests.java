package com.ajay.accountservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import com.ajay.accountservice.config.RsaSecurityConfig;
import com.ajay.accountservice.controller.TokenController;
import com.ajay.accountservice.service.TokenService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("rsa")
class RsaAuthenticationTests {
  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private JwtDecoder jwtDecoder;
  @Autowired private JwtEncoder jwtEncoder;

  @Test
  void publicEndpointDoesNotRequireAuthentication() throws Exception {
    mockMvc.perform(get("/api/public"))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist("Set-Cookie"));
  }

  @Test
  void loginIssuesRsaTokenAndPreservesAccountOwnership() throws Exception {
    String token = login("ajay", "password123");
    var jwt = jwtDecoder.decode(token);
    assertThat(jwt.getHeaders().get("alg")).isEqualTo("RS256");
    assertThat(jwt.getSubject()).isEqualTo("ajay");
    assertThat(jwt.getClaimAsString("scope")).isEqualTo("accounts.read");
    assertThat(jwt.getClaimAsStringList("authorities")).containsExactly("USER");
    assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plusSeconds(900));
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/20001").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminAuthorityDoesNotBypassAccountOwnership() throws Exception {
    String token = login("admin", "admin123");
    mockMvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void invalidCredentialsAndMalformedRequestsAreRejected() throws Exception {
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"username":"ajay","password":"wrong"}
                """))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
        .andExpect(status().isBadRequest());
    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadRequest());
  }

  @Test
  void protectedEndpointsRejectMissingAndInvalidTokens() throws Exception {
    mockMvc.perform(get("/api/accounts/10001")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/admin")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer invalid"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void rejectsExpiredTokensAndTokensWithoutAccountScope() throws Exception {
    Instant now = Instant.now();
    var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
    var expired = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now.minusSeconds(600)).expiresAt(now.minusSeconds(300))
        .claim("scope", "accounts.read").build();
    String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(header, expired)).getTokenValue();
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + expiredToken))
        .andExpect(status().isUnauthorized());

    var noScope = JwtClaimsSet.builder().issuer(RsaSecurityConfig.ISSUER).subject("ajay")
        .issuedAt(now).expiresAt(now.plusSeconds(900)).build();
    String noScopeToken = jwtEncoder.encode(JwtEncoderParameters.from(header, noScope)).getTokenValue();
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + noScopeToken))
        .andExpect(status().isForbidden());
  }

  private String login(String username, String password) throws Exception {
    String body = objectMapper.writeValueAsString(
        java.util.Map.of("username", username, "password", password));
    var result = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(header().doesNotExist("Set-Cookie"))
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.expiresIn").value(900))
        .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
  }
}

@SpringBootTest
@ActiveProfiles({"local", "rsa"})
class RsaProfileIsolationTests {
  @Autowired private ApplicationContext context;

  @Test
  void rsaTakesPrecedenceOverLocalTokenIssuance() {
    assertThat(context.getBeansOfType(JwtEncoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(JwtDecoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(TokenController.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenService.class)).isEmpty();
  }
}
