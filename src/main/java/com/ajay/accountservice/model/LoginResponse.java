package com.ajay.accountservice.model;

public record LoginResponse(
    String accessToken,
    String tokenType,
    long expiresIn
) {}
