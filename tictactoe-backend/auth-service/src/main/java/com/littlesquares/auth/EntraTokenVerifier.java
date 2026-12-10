package com.littlesquares.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.nimbusds.jose.jwk.source.RemoteJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import java.net.URL;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class EntraTokenVerifier {
    private final String tenantId;
    private final String clientId;
    private final ConfigurableJWTProcessor<SecurityContext> processor;

    public EntraTokenVerifier(@Value("${app.entra.tenant-id}") String tenantId,
            @Value("${app.entra.client-id}") String clientId) throws Exception {
        this.tenantId = tenantId;
        this.clientId = clientId;
        if (tenantId.isBlank() || clientId.isBlank()) {
            this.processor = null;
        } else {
            URL jwksUrl = new URL("https://login.microsoftonline.com/" + tenantId + "/discovery/v2.0/keys");
            JWKSource<SecurityContext> keySource = new RemoteJWKSet<>(jwksUrl);
            this.processor = new DefaultJWTProcessor<>();
            this.processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, keySource));
        }
    }

    public EntraIdentity verify(String idToken) {
        if (processor == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Microsoft sign-in is not configured.");
        }
        try {
            JWTClaimsSet claims = processor.process(idToken, null);
            if (!claims.getIssuer().equals("https://login.microsoftonline.com/" + tenantId + "/v2.0")
                    || !claims.getAudience().contains(clientId)
                    || !tenantId.equals(claims.getStringClaim("tid"))
                    || claims.getExpirationTime() == null
                    || claims.getExpirationTime().toInstant().isBefore(Instant.now())) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Microsoft ID token is not valid.");
            }
            String objectId = claims.getStringClaim("oid");
            String email = firstNonBlank(claims.getStringClaim("email"),
                    claims.getStringClaim("preferred_username"));
            String displayName = firstNonBlank(claims.getStringClaim("name"), email);
            if (objectId == null || email == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Microsoft account did not provide a usable profile.");
            }
            return new EntraIdentity(tenantId, objectId, email.toLowerCase(), displayName);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Microsoft ID token is not valid.", exception);
        }
    }

    private String firstNonBlank(String preferred, String fallback) {
        return preferred == null || preferred.isBlank() ? fallback : preferred;
    }
}
