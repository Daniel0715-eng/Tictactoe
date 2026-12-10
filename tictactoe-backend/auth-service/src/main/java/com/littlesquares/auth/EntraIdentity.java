package com.littlesquares.auth;

public record EntraIdentity(String tenantId, String objectId, String email, String displayName) {
}
