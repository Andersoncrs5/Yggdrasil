package br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response;

import java.time.OffsetDateTime;
import java.util.Objects;

public record AuthTokensDTO(
        String accessToken,
        OffsetDateTime accessTokenExpiresAt,
        String refreshToken,
        OffsetDateTime refreshTokenExpiresAt,
        String tokenType
) {

    public static final String BEARER = "Bearer";

    public AuthTokensDTO {
        Objects.requireNonNull(accessToken, "accessToken");
        Objects.requireNonNull(accessTokenExpiresAt, "accessTokenExpiresAt");
        Objects.requireNonNull(refreshToken, "refreshToken");
        Objects.requireNonNull(refreshTokenExpiresAt, "refreshTokenExpiresAt");
        Objects.requireNonNull(tokenType, "tokenType");
    }

    public static AuthTokensDTO bearer(String accessToken,
                                       OffsetDateTime accessTokenExpiresAt,
                                       String refreshToken,
                                       OffsetDateTime refreshTokenExpiresAt) {
        return new AuthTokensDTO(accessToken, accessTokenExpiresAt, refreshToken, refreshTokenExpiresAt, BEARER);
    }

    @Override
    public String toString() {
        return "AuthTokensDTO[tokenType=" + tokenType + ", accessTokenExpiresAt=" + accessTokenExpiresAt
                + ", refreshTokenExpiresAt=" + refreshTokenExpiresAt + "]";
    }
}