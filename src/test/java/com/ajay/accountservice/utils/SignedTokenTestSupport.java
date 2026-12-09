package com.ajay.accountservice.utils;

import java.util.Base64;

public final class SignedTokenTestSupport {
  private SignedTokenTestSupport() {}

  public static String withInvalidSignature(String token) {
    String[] parts = token.split("\\.");
    byte[] signature = Base64.getUrlDecoder().decode(parts[2]);
    signature[0] ^= 1;
    return parts[0] + "." + parts[1] + "."
        + Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
  }
}
