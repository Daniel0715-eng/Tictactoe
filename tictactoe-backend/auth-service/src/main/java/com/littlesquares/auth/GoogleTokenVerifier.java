package com.littlesquares.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.RemoteJWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.net.URL;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Set;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class GoogleTokenVerifier {
    private static final Set<String> GOOGLE_ISSUERS =
            Set.of("accounts.google.com", "https://accounts.google.com");

    private final String clientId;
    private final ConfigurableJWTProcessor<SecurityContext> processor;

    public GoogleTokenVerifier(@Value("${app.google.client-id}") String clientId) throws Exception {
        this.clientId = clientId;
        if (clientId.isBlank()) {
            this.processor = null;
        } else {
            URL jwksUrl = new URL("https://www.googleapis.com/oauth2/v3/certs");
            JWKSource<SecurityContext> keySource = new RemoteJWKSet<>(jwksUrl);
            this.processor = new DefaultJWTProcessor<>();
            this.processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, keySource));
        }
    }

    public GoogleIdentity verify(String idToken) {
        if (processor == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is not configured.");
        }
        try {
            JWTClaimsSet claims = processor.process(idToken, null);
            String issuer = claims.getIssuer();
            if (issuer == null || !GOOGLE_ISSUERS.contains(issuer)
                    || !claims.getAudience().contains(clientId)
                    || claims.getExpirationTime() == null
                    || claims.getExpirationTime().toInstant().isBefore(Instant.now())
                    || !Boolean.TRUE.equals(claims.getBooleanClaim("email_verified"))) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google ID token is not valid.");
            }
            String subject = claims.getSubject();
            String email = claims.getStringClaim("email");
            String displayName = claims.getStringClaim("name");
            if (subject == null || subject.isBlank() || email == null || email.isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Google account did not provide a verified email.");
            }
            if (displayName == null || displayName.isBlank()) {
                displayName = email;
            }
            return new GoogleIdentity(subject, email.toLowerCase(), displayName);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google ID token is not valid.", exception);
        }
    }

    public GoogleIdentity verifyAccessToken(String accessToken) {
            if (processor == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is not configured.");
            }
            if (accessToken == null || accessToken.isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google access token is missing.");
            }
            try {
                HttpRequest tokenRequest = HttpRequest.newBuilder()
                        .uri(URI.create("https://oauth2.googleapis.com/tokeninfo?access_token=" + accessToken))
                        .timeout(java.time.Duration.ofSeconds(10))
                        .GET()
                        .build();
                HttpResponse<String> tokenResponse = HttpClient.newHttpClient()
                        .send(tokenRequest, HttpResponse.BodyHandlers.ofString());
                if (tokenResponse.statusCode() != 200) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google access token is not valid.");
                }

                JsonNode tokenClaims = new ObjectMapper().readTree(tokenResponse.body());
                String audience = tokenClaims.path("aud").asText("");
                long expiresIn = tokenClaims.path("expires_in").asLong(0);
                if (!clientId.equals(audience) || expiresIn <= 0) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google access token is not valid.");
                }

                HttpRequest userRequest = HttpRequest.newBuilder()
                        .uri(URI.create("https://www.googleapis.com/oauth2/v3/userinfo"))
                        .header("Authorization", "Bearer " + accessToken)
                        .timeout(java.time.Duration.ofSeconds(10))
                        .GET()
                        .build();
                HttpResponse<String> userResponse = HttpClient.newHttpClient()
                        .send(userRequest, HttpResponse.BodyHandlers.ofString());
                if (userResponse.statusCode() != 200) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google access token is not valid.");
                }

                JsonNode claims = new ObjectMapper().readTree(userResponse.body());
                String subject = claims.path("sub").asText("");
                String email = claims.path("email").asText("");
                String displayName = claims.path("name").asText("");
                boolean emailVerified = claims.path("email_verified").asBoolean(false);
                if (subject.isBlank() || email.isBlank() || !emailVerified) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                            "Google account did not provide a verified email.");
                }
                if (displayName.isBlank()) displayName = email;
                return new GoogleIdentity(subject, email.toLowerCase(), displayName);
            } catch (ResponseStatusException exception) {
                throw exception;
            } catch (Exception exception) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Google access token is not valid.", exception);
            }
        }
    }

