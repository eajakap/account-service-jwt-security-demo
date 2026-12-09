package com.ajay.accountservice.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LoginRequestTest {
  private static ValidatorFactory factory;
  private static Validator validator;

  @BeforeAll
  static void createValidator() {
    factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @AfterAll
  static void closeValidator() {
    factory.close();
  }

  @Test
  void deserializesValidRequest() throws Exception {
    var request = new ObjectMapper().readValue(
        "{\"username\":\"ajay\",\"password\":\"synthetic-password\"}", LoginRequest.class);
    assertThat(request.username()).isEqualTo("ajay");
    assertThat(request.password()).isEqualTo("synthetic-password");
    assertThat(validator.validate(request)).isEmpty();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t", "\n"})
  void rejectsBlankUsername(String username) {
    assertThat(validator.validate(new LoginRequest(username, "synthetic-password")))
        .extracting(violation -> violation.getPropertyPath().toString()).containsExactly("username");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t", "\n"})
  void rejectsBlankPassword(String password) {
    assertThat(validator.validate(new LoginRequest("ajay", password)))
        .extracting(violation -> violation.getPropertyPath().toString()).containsExactly("password");
  }

  @Test
  void missingJsonFieldsFailValidation() throws Exception {
    var request = new ObjectMapper().readValue("{}", LoginRequest.class);
    assertThat(validator.validate(request))
        .extracting(violation -> violation.getPropertyPath().toString())
        .containsExactlyInAnyOrder("username", "password");
  }
}
