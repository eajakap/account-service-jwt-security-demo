package com.ajay.accountservice.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class LoginResponseTest {
  @Test
  void exposesOnlyExpectedTokenResponseFields() throws Exception {
    var response = new LoginResponse("synthetic-token", "Bearer", 900);
    var mapper = new ObjectMapper();
    var json = mapper.readTree(mapper.writeValueAsString(response));
    assertThat(json.size()).isEqualTo(3);
    assertThat(json.get("accessToken").asText()).isEqualTo("synthetic-token");
    assertThat(json.get("tokenType").asText()).isEqualTo("Bearer");
    assertThat(json.get("expiresIn").asLong()).isEqualTo(900);
    assertThat(mapper.readValue(mapper.writeValueAsString(response), LoginResponse.class))
        .isEqualTo(response);
  }
}
