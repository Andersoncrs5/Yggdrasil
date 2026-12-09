package br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

public record IssuedRefreshToken(
        UUID id,
        UUID familyId,
        String rawToken,
        OffsetDateTime expiresAt
) {

    public IssuedRefreshToken {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(familyId, "familyId");
        Objects.requireNonNull(rawToken, "rawToken");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }

    @Override
    public String toString() {
        return "IssuedRefreshToken[id=" + id + ", familyId=" + familyId + ", expiresAt=" + expiresAt + "]";
    }
}