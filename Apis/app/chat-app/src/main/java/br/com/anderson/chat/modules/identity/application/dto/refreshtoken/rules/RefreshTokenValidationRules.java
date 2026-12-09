package br.com.anderson.chat.modules.identity.application.dto.refreshtoken.rules;

public final class RefreshTokenValidationRules {

    public static final int RAW_TOKEN_LENGTH = 43;
    public static final String RAW_TOKEN_REGEX = "^[A-Za-z0-9_-]{43}$";
    public static final String RAW_TOKEN_MESSAGE = "must be a valid refresh token";

    public static final int APP_VERSION_MAX_LENGTH = 32;

    private RefreshTokenValidationRules() {
    }
}