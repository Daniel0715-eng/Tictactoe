package com.littlesquares.game;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class JwtTokens {
    private final byte[] secret;
    private final ObjectMapper objectMapper;

    public JwtTokens(@Value("${app.jwt-secret}") String encodedSecret, ObjectMapper objectMapper) {
        try {
            this.secret = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("JWT_SECRET must be a Base64-encoded key.", exception);
        }
        if (secret.length < 32) throw new IllegalStateException("JWT_SECRET must contain at least 32 bytes.");
        this.objectMapper = objectMapper;
    }

    public GamePrincipal authenticate(String authorization) {
        try {
            if (authorization == null || !authorization.startsWith("Bearer ")) throw new IllegalArgumentException();
            String[] parts = authorization.substring(7).split("\\.", -1);
            if (parts.length != 3) throw new IllegalArgumentException();
            Map<?, ?> header = objectMapper.readValue(Base64.getUrlDecoder().decode(parts[0]), Map.class);
            if (!"HS256".equals(header.get("alg"))) throw new IllegalArgumentException();
            byte[] expected = sign(parts[0] + "." + parts[1]);
            byte[] actual = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expected, actual)) throw new IllegalArgumentException();
            Map<?, ?> claims = objectMapper.readValue(Base64.getUrlDecoder().decode(parts[1]), Map.class);
            if (!(claims.get("exp") instanceof Number expiration)
                    || expiration.longValue() <= Instant.now().getEpochSecond()) throw new IllegalArgumentException();
            return new GamePrincipal(
                    (String) claims.get("sub"),
                    (String) claims.get("email"),
                    (String) claims.get("name"));
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A valid bearer token is required.");
        }
    }

    private byte[] sign(String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return mac.doFinal(value.getBytes(StandardCharsets.US_ASCII));
    }

    public record GamePrincipal(String id, String email, String displayName) {
    }
}
