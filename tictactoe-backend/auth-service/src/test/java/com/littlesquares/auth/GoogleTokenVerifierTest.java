package com.littlesquares.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class GoogleTokenVerifierTest {
    @Test
    void reportsWhenGoogleSignInIsNotConfigured() throws Exception {
        GoogleTokenVerifier verifier = new GoogleTokenVerifier("");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> verifier.verify("id-token"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
    }
}
