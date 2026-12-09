package com.ajay.accountservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import com.ajay.accountservice.utils.SignedTokenTestSupport;
import com.ajay.accountservice.service.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.context.ApplicationContext;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class TokenControllerMvcTests {
  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private JwtDecoder jwtDecoder;
  @Autowired private ApplicationContext context;

  @Test
  void createsTokenThatCanAccessOwnedAccount() throws Exception {
    MvcResult result = mockMvc.perform(post("/api/auth/token")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"username":"ajay"}
                """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.expiresIn").value(900))
        .andReturn();

    JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
    var jwt = jwtDecoder.decode(response.get("accessToken").asText());
    assertThat(jwt.getHeaders().get("alg")).isEqualTo("HS256");
    assertThat(jwt.getSubject()).isEqualTo("ajay");
    assertThat(jwt.getClaimAsString("iss")).isEqualTo("account-service-local");
    assertThat(jwt.getClaimAsString("scope")).isEqualTo("accounts.read");
    assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plusSeconds(900));
    mockMvc.perform(get("/api/accounts/10001")
            .header("Authorization", "Bearer " + response.get("accessToken").asText()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.customerId").value("ajay"));
  }

  @Test
  void rejectsUnknownSampleUser() throws Exception {
    mockMvc.perform(post("/api/auth/token")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"username":"unknown"}
                """))
        .andExpect(status().isBadRequest());
  }

  @Test
  void localProfileRegistersOnlyLocalIssuer() {
    assertThat(context.getBeansOfType(TokenController.class)).hasSize(1);
    assertThat(context.getBeansOfType(TokenService.class)).hasSize(1);
    assertThat(context.getBeansOfType(JwtEncoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(JwtDecoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(com.ajay.accountservice.controller.RsaAuthController.class)).isEmpty();
  }

  @Test
  void johnTokenIsLimitedToOwnedAccounts() throws Exception {
    var response = mockMvc.perform(post("/api/auth/token")
            .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"john\"}"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    String token = objectMapper.readTree(response).get("accessToken").asText();
    mockMvc.perform(get("/api/accounts/20001").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/accounts/missing").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  void rejectsMissingMalformedExpiredAndWrongSignatureTokens() throws Exception {
    mockMvc.perform(get("/api/accounts/10001")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer malformed"))
        .andExpect(status().isUnauthorized());
    Instant now = Instant.now();
    String expired = hmacToken(now.minusSeconds(600), now.minusSeconds(300), "accounts.read");
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + expired))
        .andExpect(status().isUnauthorized());
    String valid = hmacToken(now, now.plusSeconds(900), "accounts.read");
    mockMvc.perform(get("/api/accounts/10001")
            .header("Authorization", "Bearer " + SignedTokenTestSupport.withInvalidSignature(valid)))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + valid))
        .andExpect(status().isOk());
  }

  @Test
  void validTokenRequiresAccountScope() throws Exception {
    Instant now = Instant.now();
    String token = hmacToken(now, now.plusSeconds(900), "other");
    mockMvc.perform(get("/api/accounts/10001").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
  }

  private String hmacToken(Instant issuedAt, Instant expiresAt, String scope) {
    var claims = JwtClaimsSet.builder().subject("ajay").issuer("account-service-local")
        .issuedAt(issuedAt).expiresAt(expiresAt).claim("scope", scope).build();
    return jwtEncoder.encode(JwtEncoderParameters.from(
        JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
  }
}
