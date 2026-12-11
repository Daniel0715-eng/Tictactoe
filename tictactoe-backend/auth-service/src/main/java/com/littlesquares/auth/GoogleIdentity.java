package com.littlesquares.auth;

public record GoogleIdentity(String subject, String email, String displayName) {
}
