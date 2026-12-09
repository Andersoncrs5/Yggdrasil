package br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response;

import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.shared.bases.dto.BaseDTO;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class RefreshTokenDTO extends BaseDTO {

    private final UUID userId;

    private final UUID deviceId;

    private final UUID familyId;

    private final OffsetDateTime issuedAt;

    private final OffsetDateTime expiresAt;

    private final @Nullable OffsetDateTime rotatedAt;

    private final @Nullable UUID replacedBy;

    private final @Nullable OffsetDateTime revokedAt;

    private final @Nullable RefreshTokenRevokedReasonEnum revokedReason;

    private final RefreshTokenEntity.State state;

    public static RefreshTokenDTO from(RefreshTokenEntity token, OffsetDateTime now, Duration reuseGracePeriod) {
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(reuseGracePeriod, "reuseGracePeriod");
        return RefreshTokenDTO.builder()
                .id(token.getId())
                .version(token.getVersion())
                .createdAt(token.getCreatedAt())
                .updatedAt(token.getUpdatedAt())
                .deletedAt(token.getDeletedAt())
                .userId(token.getUserId())
                .deviceId(token.getDeviceId())
                .familyId(token.getFamilyId())
                .issuedAt(token.getIssuedAt())
                .expiresAt(token.getExpiresAt())
                .rotatedAt(token.getRotatedAt())
                .replacedBy(token.getReplacedBy())
                .revokedAt(token.getRevokedAt())
                .revokedReason(token.getRevokedReason())
                .state(token.stateAt(now, reuseGracePeriod))
                .build();
    }
}