package br.com.anderson.chat.modules.identity.domain.entity;

import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.result.Result;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class RefreshTokenEntity extends BaseEntity {

    public static final int TOKEN_HASH_LENGTH = 32;

    public enum State {
        VALID,
        EXPIRED,
        REVOKED,
        ROTATED_RECENTLY,
        REUSED
    }

    private UUID userId;
    private UUID deviceId;
    private UUID familyId;
    private byte[] tokenHash;
    private OffsetDateTime issuedAt;
    private OffsetDateTime expiresAt;
    private OffsetDateTime familyExpiresAt;
    private @Nullable OffsetDateTime rotatedAt;
    private @Nullable UUID replacedBy;
    private @Nullable OffsetDateTime revokedAt;
    private @Nullable RefreshTokenRevokedReasonEnum revokedReason;

    public static RefreshTokenEntity issueNewFamily(UUID id,
                                                    UUID userId,
                                                    UUID deviceId,
                                                    byte[] tokenHash,
                                                    Duration ttl,
                                                    Duration maxFamilyLifetime,
                                                    OffsetDateTime now) {
        Objects.requireNonNull(maxFamilyLifetime, "maxFamilyLifetime");
        Objects.requireNonNull(now, "now");
        if (maxFamilyLifetime.isZero() || maxFamilyLifetime.isNegative()) {
            throw new IllegalArgumentException("maxFamilyLifetime must be positive");
        }
        return issue(id, userId, deviceId, id, tokenHash, ttl, now.plus(maxFamilyLifetime), now);
    }

    private static RefreshTokenEntity issue(UUID id,
                                            UUID userId,
                                            UUID deviceId,
                                            UUID familyId,
                                            byte[] tokenHash,
                                            Duration ttl,
                                            OffsetDateTime familyExpiresAt,
                                            OffsetDateTime now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(familyId, "familyId");
        Objects.requireNonNull(tokenHash, "tokenHash");
        Objects.requireNonNull(ttl, "ttl");
        Objects.requireNonNull(familyExpiresAt, "familyExpiresAt");
        Objects.requireNonNull(now, "now");

        if (tokenHash.length != TOKEN_HASH_LENGTH) {
            throw new IllegalArgumentException("tokenHash must have " + TOKEN_HASH_LENGTH + " bytes (SHA-256)");
        }
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        if (!now.isBefore(familyExpiresAt)) {
            throw new IllegalArgumentException("family has already expired");
        }

        OffsetDateTime slidingExpiry = now.plus(ttl);
        OffsetDateTime expiresAt = slidingExpiry.isBefore(familyExpiresAt) ? slidingExpiry : familyExpiresAt;

        return RefreshTokenEntity.builder()
                .id(id)
                .version(0)
                .createdAt(now)
                .updatedAt(now)
                .userId(userId)
                .deviceId(deviceId)
                .familyId(familyId)
                .tokenHash(tokenHash.clone())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .familyExpiresAt(familyExpiresAt)
                .build();
    }

    public State stateAt(OffsetDateTime now, Duration reuseGracePeriod) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(reuseGracePeriod, "reuseGracePeriod");

        if (revokedAt != null) {
            return State.REVOKED;
        }
        OffsetDateTime rotated = rotatedAt;
        if (rotated != null) {
            boolean withinGrace = !reuseGracePeriod.isZero() && now.isBefore(rotated.plus(reuseGracePeriod));
            return withinGrace ? State.ROTATED_RECENTLY : State.REUSED;
        }
        if (!now.isBefore(expiresAt)) {
            return State.EXPIRED;
        }
        return State.VALID;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isRotated() {
        return rotatedAt != null;
    }

    public boolean belongsTo(UUID otherUserId, UUID otherDeviceId) {
        return userId.equals(otherUserId) && deviceId.equals(otherDeviceId);
    }

    public Result<RefreshTokenEntity> rotate(UUID successorId, byte[] successorHash, Duration ttl, OffsetDateTime now) {
        Objects.requireNonNull(successorId, "successorId");

        State state = stateAt(now, Duration.ZERO);
        if (state != State.VALID) {
            return Result.unauthorized("Refresh token is not valid");
        }

        RefreshTokenEntity successor = issue(successorId, userId, deviceId, familyId, successorHash, ttl, familyExpiresAt, now);

        this.rotatedAt = now;
        this.replacedBy = successorId;
        touch(now);

        return Result.ok(successor);
    }

    public void revoke(RefreshTokenRevokedReasonEnum reason, OffsetDateTime now) {
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(now, "now");
        if (isRevoked()) {
            return;
        }
        this.revokedAt = now;
        this.revokedReason = reason;
        touch(now);
    }

    public byte[] getTokenHash() {
        return tokenHash.clone();
    }

    @Override
    public String toString() {
        return "RefreshTokenEntity[id=" + id + ", familyId=" + familyId + ", deviceId=" + deviceId
                + ", rotated=" + isRotated() + ", revoked=" + isRevoked() + "]";
    }
}