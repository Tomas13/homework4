package com.example.secretprovider.user;

/**
 * Permissions granted to users; each becomes a Spring Security authority
 * with the same name.
 */
public enum Permission {
    /** Required to create, open and reveal secrets. */
    STANDARD
}
