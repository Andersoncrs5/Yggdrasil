package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.REFRESH_TOKENS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.filter.RefreshTokenFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity.State;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.shared.database.DatabaseErrorUtils;
import br.com.anderson.chat.support.BaseRepositoryTest;
import br.com.anderson.chat.support.IdentityTestFixtures;
import br.com.anderson.chat.support.RandomData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

class RefreshTokenJooqRepositoryTest extends BaseRepositoryTest {

    private static final Duration TTL = IdentityTestFixtures.REFRESH_TOKEN_TTL;

    @Autowired
    private RefreshTokenJooqRepository repository;

    private UserEntity user;
    private DeviceEntity device;

    @BeforeEach
    void setUp() {
        user = fixtures.createUser();
        device = fixtures.createDevice(user.getId());
    }

    private RefreshTokenEntity rotateInDomain(RefreshTokenEntity current) {
        return rotateInDomain(current, fixtures.now());
    }

    private RefreshTokenEntity rotateInDomain(RefreshTokenEntity current, OffsetDateTime at) {
        return current.rotate(UUID.randomUUID(), RandomData.bytes(32), TTL, at).requireData();
    }

    @Nested
    class InsertAndFind {

        @Test
        void insertsAndFindsById() {
            RefreshTokenEntity token = fixtures.createRefreshToken(user.getId(), device.getId());

            RefreshTokenEntity found = repository.findById(token.getId()).orElseThrow();

            assertThat(found.getUserId()).isEqualTo(user.getId());
            assertThat(found.getDeviceId()).isEqualTo(device.getId());
            assertThat(found.getFamilyId()).isEqualTo(token.getId());
            assertThat(found.getTokenHash()).isEqualTo(token.getTokenHash());
            assertThat(found.getIssuedAt()).isAtSameInstantAs(token.getIssuedAt());
            assertThat(found.getExpiresAt()).isAtSameInstantAs(token.getExpiresAt());
            assertThat(found.getFamilyExpiresAt()).isAtSameInstantAs(token.getFamilyExpiresAt());
            assertThat(found.getRotatedAt()).isNull();
            assertThat(found.getRevokedAt()).isNull();
            assertThat(found.getRevokedReason()).isNull();
        }

        @Test
        void findsByTokenHash() {
            RefreshTokenEntity token = fixtures.createRefreshToken(user.getId(), device.getId());

            assertThat(repository.findByTokenHash(token.getTokenHash()))
                    .get().extracting(RefreshTokenEntity::getId).isEqualTo(token.getId());
        }

        @Test
        void unknownOrMalformedHashReturnsEmpty() {
            assertThat(repository.findByTokenHash(RandomData.bytes(32))).isEmpty();
            assertThat(repository.findByTokenHash(RandomData.bytes(16))).isEmpty();
        }
    }

    @Nested
    class Rotation {

        @Test
        void rotatesAndInsertsSuccessorInTheSameFamily() {
            RefreshTokenEntity current = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity successor = rotateInDomain(current);

            boolean rotated = repository.rotate(current, successor);

            RefreshTokenEntity currentAfter = repository.findById(current.getId()).orElseThrow();
            RefreshTokenEntity successorAfter = repository.findById(successor.getId()).orElseThrow();
            assertThat(rotated).isTrue();
            assertThat(current.getVersion()).isEqualTo(1);
            assertThat(currentAfter.getRotatedAt()).isNotNull();
            assertThat(currentAfter.getReplacedBy()).isEqualTo(successor.getId());
            assertThat(currentAfter.getVersion()).isEqualTo(1);
            assertThat(successorAfter.getFamilyId()).isEqualTo(current.getFamilyId());
            assertThat(repository.findAllByFamilyId(current.getFamilyId()))
                    .extracting(RefreshTokenEntity::getId)
                    .containsExactly(current.getId(), successor.getId());
        }

        @Test
        void concurrentRotationOnlyOneWins() {
            RefreshTokenEntity current = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity staleCopy = repository.findById(current.getId()).orElseThrow();

            RefreshTokenEntity firstSuccessor = rotateInDomain(current);
            assertThat(repository.rotate(current, firstSuccessor)).isTrue();

            RefreshTokenEntity secondSuccessor = rotateInDomain(staleCopy);

            assertThat(repository.rotate(staleCopy, secondSuccessor)).isFalse();
            assertThat(repository.findById(secondSuccessor.getId())).isEmpty();
            assertThat(staleCopy.getVersion()).isZero();
        }

        @Test
        void revokedTokenIsNotRotated() {
            RefreshTokenEntity current = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity staleCopy = repository.findById(current.getId()).orElseThrow();
            repository.revokeFamily(current.getFamilyId(), RefreshTokenRevokedReasonEnum.LOGOUT);

            RefreshTokenEntity successor = rotateInDomain(staleCopy);

            assertThat(repository.rotate(staleCopy, successor)).isFalse();
            assertThat(repository.findById(successor.getId())).isEmpty();
        }

        @Test
        void rotatedTokenIsStillFoundByHashForReuseDetection() {
            RefreshTokenEntity current = fixtures.createRefreshToken(user.getId(), device.getId());
            repository.rotate(current, rotateInDomain(current));

            RefreshTokenEntity found = repository.findByTokenHash(current.getTokenHash()).orElseThrow();

            assertThat(found.stateAt(fixtures.now().plusMinutes(1), Duration.ZERO)).isEqualTo(State.REUSED);
        }

        @Test
        void rotateRequiresTheDomainRotationFirst() {
            RefreshTokenEntity current = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity unrelated = fixtures.newRefreshToken(user.getId(), device.getId(), fixtures.now());

            assertThatThrownBy(() -> repository.rotate(current, unrelated))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class FamilyLifetime {

        @Test
        void firstTokenIsPersistedCappedToTheFamilyDeadline() {
            RefreshTokenEntity token = fixtures.createRefreshToken(
                    user.getId(), device.getId(), TTL, Duration.ofDays(10));

            RefreshTokenEntity found = repository.findById(token.getId()).orElseThrow();

            assertThat(found.getFamilyExpiresAt()).isAtSameInstantAs(token.getIssuedAt().plusDays(10));
            assertThat(found.getExpiresAt()).isAtSameInstantAs(found.getFamilyExpiresAt());
        }

        @Test
        void successorIsPersistedWithTheInheritedDeadlineAndCappedExpiry() {
            RefreshTokenEntity current = fixtures.createRefreshToken(
                    user.getId(), device.getId(), TTL, Duration.ofDays(10));
            RefreshTokenEntity successor = rotateInDomain(current, current.getIssuedAt().plusDays(5));

            assertThat(repository.rotate(current, successor)).isTrue();

            RefreshTokenEntity found = repository.findById(successor.getId()).orElseThrow();
            assertThat(found.getFamilyExpiresAt()).isAtSameInstantAs(current.getFamilyExpiresAt());
            assertThat(found.getExpiresAt()).isAtSameInstantAs(current.getFamilyExpiresAt());
        }

        @Test
        void databaseRejectsATokenThatOutlivesItsFamily() {
            RefreshTokenEntity token = fixtures.createRefreshToken(user.getId(), device.getId());

            assertThatThrownBy(() -> dsl.update(REFRESH_TOKENS)
                    .set(REFRESH_TOKENS.EXPIRES_AT, token.getFamilyExpiresAt().plusDays(1))
                    .where(REFRESH_TOKENS.ID.eq(token.getId()))
                    .execute())
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .satisfies(error -> {
                        assertThat(DatabaseErrorUtils.extract(error).sqlState()).isEqualTo("23514");
                        assertThat(DatabaseErrorUtils.extract(error).constraint())
                                .isEqualTo("ck_refresh_tokens_family_expiry");
                    });
        }
    }

    @Nested
    class Revocation {

        @Test
        void revokesTheWholeFamilyKeepingThePreviousReason() {
            RefreshTokenEntity first = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity second = rotateInDomain(first);
            repository.rotate(first, second);
            repository.revokeAllByDeviceId(device.getId(), RefreshTokenRevokedReasonEnum.LOGOUT);

            RefreshTokenEntity third = fixtures.createRefreshToken(user.getId(), device.getId());

            int revoked = repository.revokeFamily(first.getFamilyId(), RefreshTokenRevokedReasonEnum.REUSE_DETECTED);

            assertThat(revoked).isZero();
            assertThat(repository.findById(first.getId()).orElseThrow().getRevokedReason())
                    .isEqualTo(RefreshTokenRevokedReasonEnum.LOGOUT);
            assertThat(repository.findById(third.getId()).orElseThrow().getRevokedAt()).isNull();
        }

        @Test
        void revokeFamilyRevokesActiveTokens() {
            RefreshTokenEntity first = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity second = rotateInDomain(first);
            repository.rotate(first, second);

            int revoked = repository.revokeFamily(first.getFamilyId(), RefreshTokenRevokedReasonEnum.REUSE_DETECTED);

            assertThat(revoked).isEqualTo(2);
            assertThat(repository.findAllByFamilyId(first.getFamilyId()))
                    .allSatisfy(token -> {
                        assertThat(token.isRevoked()).isTrue();
                        assertThat(token.getRevokedReason()).isEqualTo(RefreshTokenRevokedReasonEnum.REUSE_DETECTED);
                    });
        }

        @Test
        void revokesAllTokensOfADevice() {
            DeviceEntity otherDevice = fixtures.createDevice(user.getId());
            RefreshTokenEntity onDevice = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity onOtherDevice = fixtures.createRefreshToken(user.getId(), otherDevice.getId());

            int revoked = repository.revokeAllByDeviceId(device.getId(), RefreshTokenRevokedReasonEnum.DEVICE_REVOKED);

            assertThat(revoked).isEqualTo(1);
            assertThat(repository.findById(onDevice.getId()).orElseThrow().getRevokedReason())
                    .isEqualTo(RefreshTokenRevokedReasonEnum.DEVICE_REVOKED);
            assertThat(repository.findById(onOtherDevice.getId()).orElseThrow().isRevoked()).isFalse();
        }

        @Test
        void revokesAllTokensOfAUser() {
            DeviceEntity otherDevice = fixtures.createDevice(user.getId());
            fixtures.createRefreshToken(user.getId(), device.getId());
            fixtures.createRefreshToken(user.getId(), otherDevice.getId());

            int revoked = repository.revokeAllByUserId(user.getId(), RefreshTokenRevokedReasonEnum.ADMIN);

            assertThat(revoked).isEqualTo(2);
        }

        @Test
        void revokesAllTokensOfAUserExceptOneDevice() {
            DeviceEntity otherDevice = fixtures.createDevice(user.getId());
            RefreshTokenEntity kept = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity revokedToken = fixtures.createRefreshToken(user.getId(), otherDevice.getId());

            int revoked = repository.revokeAllByUserIdExceptDevice(
                    user.getId(), device.getId(), RefreshTokenRevokedReasonEnum.DEVICE_REVOKED);

            assertThat(revoked).isEqualTo(1);
            assertThat(repository.findById(kept.getId()).orElseThrow().isRevoked()).isFalse();
            assertThat(repository.findById(revokedToken.getId()).orElseThrow().getRevokedReason())
                    .isEqualTo(RefreshTokenRevokedReasonEnum.DEVICE_REVOKED);
        }

        @Test
        void domainRevocationIsPersistedByUpdate() {
            RefreshTokenEntity token = fixtures.createRevokedRefreshToken(
                    user.getId(), device.getId(), RefreshTokenRevokedReasonEnum.LOGOUT);

            RefreshTokenEntity found = repository.findById(token.getId()).orElseThrow();

            assertThat(found.getRevokedReason()).isEqualTo(RefreshTokenRevokedReasonEnum.LOGOUT);
            assertThat(found.getVersion()).isEqualTo(1);
        }

        @Test
        void updateWithStaleVersionFails() {
            RefreshTokenEntity token = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity copyA = repository.findById(token.getId()).orElseThrow();
            RefreshTokenEntity copyB = repository.findById(token.getId()).orElseThrow();

            copyA.revoke(RefreshTokenRevokedReasonEnum.LOGOUT, fixtures.now());
            repository.update(copyA);

            copyB.revoke(RefreshTokenRevokedReasonEnum.ADMIN, fixtures.now());

            assertThatThrownBy(() -> repository.update(copyB))
                    .isInstanceOf(OptimisticLockingFailureException.class);
        }
    }

    @Nested
    class Cleanup {

        @Test
        void deletesOnlyExpiredTokens() {
            RefreshTokenEntity expired = fixtures.createExpiredRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity valid = fixtures.createRefreshToken(user.getId(), device.getId());

            repository.deleteExpiredBefore(fixtures.now(), 1000);

            assertThat(repository.findByIdWithDeleted(expired.getId())).isEmpty();
            assertThat(repository.findById(valid.getId())).isPresent();
        }

        @Test
        void rejectsInvalidBatchSize() {
            assertThatThrownBy(() -> repository.deleteExpiredBefore(fixtures.now(), 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Search {

        @Test
        void filtersByFamilyAndRotation() {
            RefreshTokenEntity first = fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity second = rotateInDomain(first);
            repository.rotate(first, second);

            RefreshTokenFilterDTO notRotated = RefreshTokenFilterDTO.builder()
                    .familyId(first.getFamilyId())
                    .rotated(false)
                    .build();

            assertThat(repository.search(notRotated).requireData().content())
                    .extracting(RefreshTokenEntity::getId).containsExactly(second.getId());
        }

        @Test
        void filtersByRevokedReason() {
            fixtures.createRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity revoked = fixtures.createRevokedRefreshToken(
                    user.getId(), device.getId(), RefreshTokenRevokedReasonEnum.ADMIN);

            RefreshTokenFilterDTO filter = RefreshTokenFilterDTO.builder()
                    .deviceId(device.getId())
                    .revokedReasons(Set.of(RefreshTokenRevokedReasonEnum.ADMIN))
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(RefreshTokenEntity::getId).containsExactly(revoked.getId());
        }

        @Test
        void filtersByExpiration() {
            RefreshTokenEntity expired = fixtures.createExpiredRefreshToken(user.getId(), device.getId());
            RefreshTokenEntity valid = fixtures.createRefreshToken(user.getId(), device.getId());

            RefreshTokenFilterDTO onlyExpired = RefreshTokenFilterDTO.builder()
                    .deviceId(device.getId())
                    .expired(true)
                    .build();
            RefreshTokenFilterDTO onlyValid = RefreshTokenFilterDTO.builder()
                    .deviceId(device.getId())
                    .expired(false)
                    .build();

            assertThat(repository.search(onlyExpired).requireData().content())
                    .extracting(RefreshTokenEntity::getId).containsExactly(expired.getId());
            assertThat(repository.search(onlyValid).requireData().content())
                    .extracting(RefreshTokenEntity::getId).containsExactly(valid.getId());
        }
    }
}