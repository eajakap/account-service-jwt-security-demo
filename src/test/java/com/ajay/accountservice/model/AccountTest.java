package com.ajay.accountservice.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class AccountTest {
  @Test
  void serializesAccountContractAndPreservesDecimalBalance() throws Exception {
    var account = new Account("10001", "ajay", "CHECKING", new BigDecimal("2500.00"));
    var mapper = new ObjectMapper();
    var json = mapper.readTree(mapper.writeValueAsString(account));
    assertThat(json.size()).isEqualTo(4);
    assertThat(json.get("accountId").asText()).isEqualTo("10001");
    assertThat(json.get("customerId").asText()).isEqualTo("ajay");
    assertThat(json.get("accountType").asText()).isEqualTo("CHECKING");
    assertThat(json.get("balance").decimalValue()).isEqualByComparingTo("2500.00");
    assertThat(mapper.readValue(mapper.writeValueAsString(account), Account.class)).isEqualTo(account);
  }
}
