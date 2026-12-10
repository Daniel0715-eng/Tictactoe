package com.littlesquares.contracts;

import java.time.Instant;

public record UserRegisteredEvent(String userId, String email, String displayName, Instant registeredAt) {
}
