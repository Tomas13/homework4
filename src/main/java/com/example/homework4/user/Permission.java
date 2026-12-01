package com.example.homework4.user;

/**
 * Permissions granted to users. Each one becomes a Spring Security
 * authority with the same name (e.g. "VIEW_INFO").
 */
public enum Permission {
    /** Allows GET /info. */
    VIEW_INFO,
    /** Allows GET /admin. */
    VIEW_ADMIN
}
