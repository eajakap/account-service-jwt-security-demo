package com.ajay.accountservice;

import java.util.Base64;

final class SignedTokenTestSupport {
  private SignedTokenTestSupport() {}

  static String withInvalidSignature(String token) {
    String[] parts = token.split("\\.");
    byte[] signature = Base64.getUrlDecoder().decode(parts[2]);
    signature[0] ^= 1;
    return parts[0] + "." + parts[1] + "."
        + Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
  }
}
