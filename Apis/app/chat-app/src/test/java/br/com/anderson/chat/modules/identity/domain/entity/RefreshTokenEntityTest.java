package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity.State;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;

class RefreshTokenEntityTest {

    private static final UUID TOKEN_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID SUCCESSOR_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID DEVICE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final Duration TTL = Duration.ofDays(30);
    private static final Duration FAMILY_LIFETIME = Duration.ofDays(90);
    private static final Duration GRACE = Duration.ofSeconds(10);

    private static byte[] hash(int seed) {
        byte[] bytes = new byte[32];
        Arrays.fill(bytes, (byte) seed);
        return bytes;
    }

    private static RefreshTokenEntity newToken() {
        return RefreshTokenEntity.issueNewFamily(TOKEN_ID, USER_ID, DEVICE_ID, hash(1), TTL, FAMILY_LIFETIME, T0);
    }

    @Nested
    class Issuing {

        @Test
        void opensAFamilyWithItsOwnId() {
            RefreshTokenEntity token = newToken();

            assertThat(token.getFamilyId()).isEqualTo(TOKEN_ID);
            assertThat(token.getIssuedAt()).isEqualTo(T0);
            assertThat(token.getCreatedAt()).isEqualTo(T0);
            assertThat(token.getExpiresAt()).isEqualTo(T0.plus(TTL));
            assertThat(token.getFamilyExpiresAt()).isEqualTo(T0.plus(FAMILY_LIFETIME));
            assertThat(token.getVersion()).isZero();
            assertThat(token.belongsTo(USER_ID, DEVICE_ID)).isTrue();
        }

        @Test
        void hashMustHave32Bytes() {
            assertThatThrownBy(() -> RefreshTokenEntity.issueNewFamily(
                    TOKEN_ID, USER_ID, DEVICE_ID, new byte[16], TTL, FAMILY_LIFETIME, T0))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void ttlMustBePositive() {
            assertThatThrownBy(() -> RefreshTokenEntity.issueNewFamily(
                    TOKEN_ID, USER_ID, DEVICE_ID, hash(1), Duration.ZERO, FAMILY_LIFETIME, T0))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void familyLifetimeMustBePositive() {
            assertThatThrownBy(() -> RefreshTokenEntity.issueNewFamily(
                    TOKEN_ID, USER_ID, DEVICE_ID, hash(1), TTL, Duration.ZERO, T0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> RefreshTokenEntity.issueNewFamily(
                    TOKEN_ID, USER_ID, DEVICE_ID, hash(1), TTL, Duration.ofDays(-1), T0))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void hashIsCopiedOnTheWayInAndOut() {
            byte[] original = hash(1);
            RefreshTokenEntity token = RefreshTokenEntity.issueNewFamily(
                    TOKEN_ID, USER_ID, DEVICE_ID, original, TTL, FAMILY_LIFETIME, T0);

            original[0] = 9;
            token.getTokenHash()[1] = 9;

            assertThat(token.getTokenHash()).isEqualTo(hash(1));
        }
    }

    @Nested
    class FamilyLifetime {

        @Test
        void firstTokenIsCappedWhenTheFamilyIsShorterThanTheTtl() {
            RefreshTokenEntity token = RefreshTokenEntity.issueNewFamily(
                    TOKEN_ID, USER_ID, DEVICE_ID, hash(1), TTL, Duration.ofDays(10), T0);

            assertThat(token.getExpiresAt()).isEqualTo(T0.plusDays(10));
            assertThat(token.getFamilyExpiresAt()).isEqualTo(T0.plusDays(10));
        }

        @Test
        void successorInheritsTheFamilyDeadline() {
            RefreshTokenEntity token = newToken();

            RefreshTokenEntity successor = token.rotate(SUCCESSOR_ID, hash(2), TTL, T0.plusDays(1)).requireData();

            assertThat(successor.getFamilyExpiresAt()).isEqualTo(token.getFamilyExpiresAt());
            assertThat(successor.getExpiresAt()).isEqualTo(T0.plusDays(31));
        }

        @Test
        void slidingRenewalsStopAtTheFamilyDeadline() {
            RefreshTokenEntity first = newToken();
            RefreshTokenEntity second = first.rotate(UUID.randomUUID(), hash(2), TTL, T0.plusDays(29)).requireData();
            RefreshTokenEntity third = second.rotate(UUID.randomUUID(), hash(3), TTL, T0.plusDays(58)).requireData();
            RefreshTokenEntity fourth = third.rotate(UUID.randomUUID(), hash(4), TTL, T0.plusDays(87)).requireData();

            assertThat(second.getExpiresAt()).isEqualTo(T0.plusDays(59));
            assertThat(third.getExpiresAt()).isEqualTo(T0.plusDays(88));
            assertThat(fourth.getExpiresAt()).isEqualTo(T0.plus(FAMILY_LIFETIME));
            assertThat(fourth.getExpiresAt()).isBeforeOrEqualTo(fourth.getFamilyExpiresAt());
        }

        @Test
        void familyEndsWhenItsDeadlineIsReached() {
            RefreshTokenEntity first = newToken();
            RefreshTokenEntity second = first.rotate(UUID.randomUUID(), hash(2), TTL, T0.plusDays(29)).requireData();
            RefreshTokenEntity third = second.rotate(UUID.randomUUID(), hash(3), TTL, T0.plusDays(58)).requireData();
            RefreshTokenEntity fourth = third.rotate(UUID.randomUUID(), hash(4), TTL, T0.plusDays(87)).requireData();

            OffsetDateTime deadline = T0.plus(FAMILY_LIFETIME);

            assertThat(fourth.stateAt(deadline.minusSeconds(1), GRACE)).isEqualTo(State.VALID);
            assertThat(fourth.stateAt(deadline, GRACE)).isEqualTo(State.EXPIRED);
            assertThat(fourth.rotate(UUID.randomUUID(), hash(5), TTL, deadline).getStatus()).isEqualTo(401);
            assertThat(fourth.isRotated()).isFalse();
        }
    }

    @Nested
    class State_ {

        @Test
        void validUntilItExpires() {
            RefreshTokenEntity token = newToken();

            assertThat(token.stateAt(T0.plusDays(29), GRACE)).isEqualTo(State.VALID);
            assertThat(token.stateAt(T0.plus(TTL), GRACE)).isEqualTo(State.EXPIRED);
        }

        @Test
        void revokedTakesPrecedence() {
            RefreshTokenEntity token = newToken();
            token.revoke(RefreshTokenRevokedReasonEnum.LOGOUT, T0.plusMinutes(1));

            assertThat(token.stateAt(T0.plusMinutes(2), GRACE)).isEqualTo(State.REVOKED);
        }

        @Test
        void rotatedIsRaceInsideTheWindowAndReuseOutside() {
            RefreshTokenEntity token = newToken();
            token.rotate(SUCCESSOR_ID, hash(2), TTL, T0);

            assertThat(token.stateAt(T0.plusSeconds(5), GRACE)).isEqualTo(State.ROTATED_RECENTLY);
            assertThat(token.stateAt(T0.plusSeconds(10), GRACE)).isEqualTo(State.REUSED);
        }

        @Test
        void withoutAWindowAnyReplayIsReuse() {
            RefreshTokenEntity token = newToken();
            token.rotate(SUCCESSOR_ID, hash(2), TTL, T0);

            assertThat(token.stateAt(T0.plusSeconds(1), Duration.ZERO)).isEqualTo(State.REUSED);
        }
    }

    @Nested
    class Rotation {

        @Test
        void createsASuccessorInTheSameFamily() {
            RefreshTokenEntity token = newToken();
            OffsetDateTime t1 = T0.plusDays(1);

            Result<RefreshTokenEntity> result = token.rotate(SUCCESSOR_ID, hash(2), TTL, t1);

            RefreshTokenEntity successor = result.requireData();
            assertThat(successor.getId()).isEqualTo(SUCCESSOR_ID);
            assertThat(successor.getFamilyId()).isEqualTo(token.getFamilyId());
            assertThat(successor.belongsTo(USER_ID, DEVICE_ID)).isTrue();
            assertThat(successor.getExpiresAt()).isEqualTo(t1.plus(TTL));
            assertThat(token.getRotatedAt()).isEqualTo(t1);
            assertThat(token.getReplacedBy()).isEqualTo(SUCCESSOR_ID);
            assertThat(token.getUpdatedAt()).isEqualTo(t1);
        }

        @Test
        void doesNotRotateTwice() {
            RefreshTokenEntity token = newToken();
            token.rotate(SUCCESSOR_ID, hash(2), TTL, T0);

            assertThat(token.rotate(UUID.randomUUID(), hash(3), TTL, T0.plusSeconds(1)).getStatus()).isEqualTo(401);
        }

        @Test
        void doesNotRotateExpiredOrRevoked() {
            RefreshTokenEntity expired = newToken();
            RefreshTokenEntity revoked = newToken();
            revoked.revoke(RefreshTokenRevokedReasonEnum.ADMIN, T0);

            assertThat(expired.rotate(SUCCESSOR_ID, hash(2), TTL, T0.plus(TTL)).getStatus()).isEqualTo(401);
            assertThat(revoked.rotate(SUCCESSOR_ID, hash(2), TTL, T0.plusMinutes(1)).getStatus()).isEqualTo(401);
            assertThat(expired.isRotated()).isFalse();
        }
    }

    @Nested
    class Revocation {

        @Test
        void revokingTwiceKeepsTheFirst() {
            RefreshTokenEntity token = newToken();
            token.revoke(RefreshTokenRevokedReasonEnum.LOGOUT, T0.plusMinutes(1));

            token.revoke(RefreshTokenRevokedReasonEnum.REUSE_DETECTED, T0.plusMinutes(2));

            assertThat(token.getRevokedAt()).isEqualTo(T0.plusMinutes(1));
            assertThat(token.getRevokedReason()).isEqualTo(RefreshTokenRevokedReasonEnum.LOGOUT);
        }

        @Test
        void reuseIsASecurityIncident() {
            assertThat(RefreshTokenRevokedReasonEnum.REUSE_DETECTED.isSecurityIncident()).isTrue();
            assertThat(RefreshTokenRevokedReasonEnum.LOGOUT.isSecurityIncident()).isFalse();
        }

        @Test
        void reasonRoundTripsThroughTheDatabaseValue() {
            for (RefreshTokenRevokedReasonEnum reason : RefreshTokenRevokedReasonEnum.values()) {
                assertThat(RefreshTokenRevokedReasonEnum.fromDbValue(reason.dbValue())).isEqualTo(reason);
            }
            assertThatThrownBy(() -> RefreshTokenRevokedReasonEnum.fromDbValue("EXPIRED"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void toStringDoesNotExposeTheHash() {
        assertThat(newToken().toString()).doesNotContain("tokenHash");
    }
}