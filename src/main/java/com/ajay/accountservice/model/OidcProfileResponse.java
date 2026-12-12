package com.ajay.accountservice.model;

/** Non-sensitive identity claims of the signed-in OIDC user. Never contains tokens. */
public record OidcProfileResponse(
    String subject,
    String preferredUsername,
    String email,
    String givenName,
    String familyName
) {}
