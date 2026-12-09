package com.ajay.accountservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajay.accountservice.controller.RsaAuthController;
import com.ajay.accountservice.controller.TokenController;
import com.ajay.accountservice.service.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AccountServiceApplicationTests {
  @Autowired private ApplicationContext context;
  @Autowired private MockMvc mockMvc;

  @Test
  void defaultProfileValidatesHmacButDoesNotRegisterAnIssuer() throws Exception {
    assertThat(context.getBeansOfType(JwtDecoder.class)).hasSize(1);
    assertThat(context.getBeansOfType(JwtEncoder.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenController.class)).isEmpty();
    assertThat(context.getBeansOfType(TokenService.class)).isEmpty();
    assertThat(context.getBeansOfType(RsaAuthController.class)).isEmpty();
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    mockMvc.perform(get("/api/accounts/10001")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/auth/token")).andExpect(status().isNotFound());
  }
}
