package com.littlesquares.auth;

import com.littlesquares.contracts.UserRegisteredEvent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokens jwtTokens;
    private final EntraTokenVerifier entraVerifier;
    private final KafkaTemplate<String, UserRegisteredEvent> kafka;

    public AuthController(UserRepository users, PasswordEncoder passwordEncoder, JwtTokens jwtTokens,
            EntraTokenVerifier entraVerifier, KafkaTemplate<String, UserRegisteredEvent> kafka) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokens = jwtTokens;
        this.entraVerifier = entraVerifier;
        this.kafka = kafka;
    }

    @PostMapping("/signup")
    @Transactional
    public AuthResponse signup(@Valid @RequestBody SignupRequest request) {
        validatePasswordLength(request.password());
        String email = request.email().trim().toLowerCase();
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        UserAccount user = new UserAccount(email, request.displayName().trim(),
                passwordEncoder.encode(request.password()), null);
        users.save(user);
        publishRegistration(user);
        return response(user);
    }

    @PostMapping("/signin")
    public AuthResponse signin(@Valid @RequestBody SigninRequest request) {
        validatePasswordLength(request.password());
        UserAccount user = users.findByEmailIgnoreCase(request.email().trim())
                .filter(account -> account.getPasswordHash() != null
                        && passwordEncoder.matches(request.password(), account.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Email or password is incorrect."));
        return response(user);
    }

    @PostMapping("/sso")
    @Transactional
    public AuthResponse sso(@Valid @RequestBody SsoRequest request) {
        EntraIdentity identity = entraVerifier.verify(request.idToken());
        String subject = identity.tenantId() + ":" + identity.objectId();
        UserAccount user = users.findByEntraSubject(subject).orElseGet(() -> {
            UserAccount created = new UserAccount(identity.email(), identity.displayName(), null, subject);
            if (users.findByEmailIgnoreCase(identity.email()).isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This email already has a password account. Sign in with email and password.");
            }
            UserAccount saved = users.save(created);
            publishRegistration(saved);
            return saved;
        });
        return response(user);
    }

    private void publishRegistration(UserAccount user) {
        UserRegisteredEvent event = new UserRegisteredEvent(user.getId().toString(), user.getEmail(),
                user.getDisplayName(), Instant.now());
        try {
            kafka.send("users.registered", user.getId().toString(), event).get(10, TimeUnit.SECONDS);
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Account creation is temporarily unavailable. Please try again.", exception);
        }
    }

    private AuthResponse response(UserAccount user) {
        UserView view = new UserView(user.getId().toString(), user.getEmail(), user.getDisplayName());
        return new AuthResponse(jwtTokens.issue(view), view);
    }

    private void validatePasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes.");
        }
    }

    public record SignupRequest(
            @NotBlank @Size(min = 2, max = 80) String displayName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72) String password) {}

    public record SigninRequest(@NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72) String password) {}

    public record SsoRequest(@NotBlank String idToken) {}
    public record UserView(String id, String email, String displayName) {}
    public record AuthResponse(String token, UserView user) {}
}
