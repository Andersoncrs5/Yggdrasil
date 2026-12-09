package br.com.anderson.chat.modules.identity.port.out;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface AccessTokenIssuer {

    IssuedAccessToken issue(UUID userId, UUID deviceId, OffsetDateTime now);

    record IssuedAccessToken(String token, OffsetDateTime expiresAt) {

        @Override
        public String toString() {
            return "IssuedAccessToken[expiresAt=" + expiresAt + "]";
        }
    }
}