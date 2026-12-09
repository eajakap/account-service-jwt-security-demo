package com.ajay.accountservice.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RsaDemoControllerTest {
  private final RsaDemoController controller = new RsaDemoController();

  @Test
  void publicEndpointReturnsMessage() {
    assertThat(controller.publicEndpoint()).containsEntry("message", "This endpoint is public");
  }

  @Test
  void adminEndpointReturnsMessage() {
    assertThat(controller.adminEndpoint())
        .containsEntry("message", "This endpoint requires ADMIN authority");
  }
}
