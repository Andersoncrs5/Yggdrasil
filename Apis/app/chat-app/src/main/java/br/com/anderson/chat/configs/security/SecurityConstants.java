package br.com.anderson.chat.configs.security;

public final class SecurityConstants {

    public static final String ROLES_CLAIM = "roles";
    public static final String DEVICE_CLAIM = "did";
    public static final String ROLE_AUTHORITY_PREFIX = "ROLE_";
    public static final String SUPER_ADMIN_ROLE = "SUPER_ADMIN";
    public static final String WILDCARD_PERMISSION = "system:all";

    private SecurityConstants() {
    }
}