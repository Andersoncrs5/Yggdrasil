package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.filter.WebauthnCredentialFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import br.com.anderson.chat.support.BaseRepositoryTest;
import br.com.anderson.chat.support.RandomData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class WebauthnCredentialJooqRepositoryTest extends BaseRepositoryTest {

    @Autowired
    private WebauthnCredentialJooqRepository repository;

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = fixtures.createUserWithPasskey();
    }

    @Nested
    class InsertAndFind {

        @Test
        void persistsAllFieldsAndFindsByCredentialId() {
            WebauthnCredentialEntity credential = fixtures.createCredential(user.getId(), "Anderson's iPhone");

            WebauthnCredentialEntity found = repository.findByCredentialId(credential.getCredentialId()).orElseThrow();

            assertThat(found.getId()).isEqualTo(credential.getId());
            assertThat(found.getUserId()).isEqualTo(user.getId());
            assertThat(found.getCredentialId()).containsExactly(credential.getCredentialId());
            assertThat(found.getPublicKeyCose()).containsExactly(credential.getPublicKeyCose());
            assertThat(found.getSignCount()).isZero();
            assertThat(found.getAaguid()).isEqualTo(credential.getAaguid());
            assertThat(found.getAttestationFormat()).isEqualTo("none");
            assertThat(found.getTransports())
                    .containsExactlyInAnyOrder(AuthenticatorTransportEnum.INTERNAL, AuthenticatorTransportEnum.HYBRID);
            assertThat(found.isUvInitialized()).isTrue();
            assertThat(found.isBackupEligible()).isTrue();
            assertThat(found.isBackupState()).isTrue();
            assertThat(found.getLabel()).isEqualTo("Anderson's iPhone");
            assertThat(found.getLastUsedAt()).isNull();
            assertThat(found.getCreatedAt()).isAtSameInstantAs(credential.getCreatedAt());
        }

        @Test
        void unknownOrEmptyCredentialIdReturnsEmpty() {
            assertThat(repository.findByCredentialId(RandomData.bytes(32))).isEmpty();
            assertThat(repository.findByCredentialId(new byte[0])).isEmpty();
            assertThat(repository.existsByCredentialId(new byte[0])).isFalse();
        }

        @Test
        void findIgnoresDeletedButExistsCountsThem() {
            WebauthnCredentialEntity deleted = fixtures.createDeletedCredential(user.getId());

            assertThat(repository.findByCredentialId(deleted.getCredentialId())).isEmpty();
            assertThat(repository.existsByCredentialId(deleted.getCredentialId())).isTrue();
        }

        @Test
        void duplicateCredentialIdIsRejectedEvenForAnotherUser() {
            WebauthnCredentialEntity credential = fixtures.createCredential(user.getId());
            UserEntity other = fixtures.createUser();
            WebauthnCredentialEntity duplicate = fixtures.newCredential(other.getId());
            WebauthnCredentialEntity clash = WebauthnCredentialEntity.builder()
                    .id(duplicate.getId())
                    .userId(other.getId())
                    .credentialId(credential.getCredentialId())
                    .publicKeyCose(duplicate.getPublicKeyCose())
                    .signCount(0L)
                    .createdAt(duplicate.getCreatedAt())
                    .updatedAt(duplicate.getUpdatedAt())
                    .build();

            assertThatThrownBy(() -> repository.insert(clash))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void emptyTransportsAreStoredAsNullAndReadAsEmpty() {
            WebauthnCredentialEntity base = fixtures.newCredential(user.getId());
            WebauthnCredentialEntity credential = WebauthnCredentialEntity.builder()
                    .id(base.getId())
                    .userId(user.getId())
                    .credentialId(base.getCredentialId())
                    .publicKeyCose(base.getPublicKeyCose())
                    .signCount(0L)
                    .createdAt(base.getCreatedAt())
                    .updatedAt(base.getUpdatedAt())
                    .build();
            repository.insert(credential);

            WebauthnCredentialEntity found = repository.findById(credential.getId()).orElseThrow();

            assertThat(found.getTransports()).isEmpty();
            assertThat(found.getLabel()).isNull();
        }

        @Test
        void listsAndCountsOnlyActiveCredentialsOfTheUser() {
            WebauthnCredentialEntity first = fixtures.createCredential(user.getId());
            WebauthnCredentialEntity second = fixtures.createCredential(user.getId());
            fixtures.createDeletedCredential(user.getId());
            fixtures.createCredential(fixtures.createUser().getId());

            assertThat(repository.findAllActiveByUserId(user.getId()))
                    .extracting(WebauthnCredentialEntity::getId)
                    .containsExactly(first.getId(), second.getId());
            assertThat(repository.countActiveByUserId(user.getId())).isEqualTo(2);
        }
    }

    @Nested
    class RecordAssertion {

        @Test
        void advancesTheCounterAndRecordsUsage() {
            WebauthnCredentialEntity credential = fixtures.createCredential(user.getId());

            assertThat(repository.recordAssertion(credential.getId(), 5, false, true)).isTrue();

            WebauthnCredentialEntity found = repository.findById(credential.getId()).orElseThrow();
            assertThat(found.getSignCount()).isEqualTo(5);
            assertThat(found.isBackupState()).isFalse();
            assertThat(found.getLastUsedAt()).isNotNull();
            assertThat(found.getVersion()).isEqualTo(1);
        }

        @Test
        void acceptsZeroWhenTheAuthenticatorDoesNotUseACounter() {
            WebauthnCredentialEntity credential = fixtures.createCredential(user.getId());

            assertThat(repository.recordAssertion(credential.getId(), 0, true, true)).isTrue();
            assertThat(repository.recordAssertion(credential.getId(), 0, true, true)).isTrue();

            assertThat(repository.findById(credential.getId()).orElseThrow().getVersion()).isEqualTo(2);
        }

        @Test
        void rejectsARegressedOrRepeatedCounter() {
            WebauthnCredentialEntity credential = fixtures.createCredential(user.getId());
            repository.recordAssertion(credential.getId(), 10, true, true);

            assertThat(repository.recordAssertion(credential.getId(), 10, true, true)).isFalse();
            assertThat(repository.recordAssertion(credential.getId(), 3, true, true)).isFalse();
            assertThat(repository.recordAssertion(credential.getId(), 0, true, true)).isFalse();

            WebauthnCredentialEntity found = repository.findById(credential.getId()).orElseThrow();
            assertThat(found.getSignCount()).isEqualTo(10);
            assertThat(found.getVersion()).isEqualTo(1);
        }

        @Test
        void userVerificationNeverResetsUvInitialized() {
            WebauthnCredentialEntity credential = fixtures.createCredential(user.getId());

            repository.recordAssertion(credential.getId(), 1, true, false);

            assertThat(repository.findById(credential.getId()).orElseThrow().isUvInitialized()).isTrue();
        }

        @Test
        void ignoresDeletedCredentials() {
            WebauthnCredentialEntity deleted = fixtures.createDeletedCredential(user.getId());

            assertThat(repository.recordAssertion(deleted.getId(), 1, true, true)).isFalse();
        }

        @Test
        void rejectsANegativeCounter() {
            WebauthnCredentialEntity credential = fixtures.createCredential(user.getId());

            assertThatThrownBy(() -> repository.recordAssertion(credential.getId(), -1, true, true))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Deletion {

        @Test
        void userCanDeleteOnlyTheirOwnCredential() {
            WebauthnCredentialEntity credential = fixtures.createCredential(user.getId());
            UserEntity other = fixtures.createUser();

            assertThat(repository.softDeleteByIdAndUserId(credential.getId(), other.getId())).isFalse();
            assertThat(repository.softDeleteByIdAndUserId(credential.getId(), user.getId())).isTrue();
            assertThat(repository.softDeleteByIdAndUserId(credential.getId(), user.getId())).isFalse();

            WebauthnCredentialEntity found = repository.findByIdWithDeleted(credential.getId()).orElseThrow();
            assertThat(found.isDeleted()).isTrue();
            assertThat(found.getVersion()).isEqualTo(1);
        }

        @Test
        void deletesAllCredentialsOfAUser() {
            fixtures.createCredential(user.getId());
            fixtures.createCredential(user.getId());
            fixtures.createDeletedCredential(user.getId());

            assertThat(repository.softDeleteAllByUserId(user.getId())).isEqualTo(2);
            assertThat(repository.countActiveByUserId(user.getId())).isZero();
        }
    }

    @Nested
    class Search {

        @Test
        void filtersByUsage() {
            WebauthnCredentialEntity used = fixtures.createCredential(user.getId());
            WebauthnCredentialEntity unused = fixtures.createCredential(user.getId());
            repository.recordAssertion(used.getId(), 1, true, true);

            WebauthnCredentialFilterDTO usedFilter = WebauthnCredentialFilterDTO.builder()
                    .userId(user.getId())
                    .used(true)
                    .build();
            WebauthnCredentialFilterDTO unusedFilter = WebauthnCredentialFilterDTO.builder()
                    .userId(user.getId())
                    .used(false)
                    .build();

            assertThat(repository.search(usedFilter).requireData().content())
                    .extracting(WebauthnCredentialEntity::getId).containsExactly(used.getId());
            assertThat(repository.search(unusedFilter).requireData().content())
                    .extracting(WebauthnCredentialEntity::getId).containsExactly(unused.getId());
        }

        @Test
        void filtersByLabel() {
            String token = RandomData.lowerAlnum(10);
            WebauthnCredentialEntity match = fixtures.createCredential(user.getId(), "Pixel " + token);
            fixtures.createCredential(user.getId(), "Other");

            WebauthnCredentialFilterDTO filter = WebauthnCredentialFilterDTO.builder()
                    .userId(user.getId())
                    .label(token)
                    .labelMatch(StringMatchModeEnum.CONTAINS)
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(WebauthnCredentialEntity::getId).containsExactly(match.getId());
        }

        @Test
        void filtersByUserCriteria() {
            String email = RandomData.email();
            UserEntity target = fixtures.createUser(RandomData.phone(), email, RandomData.displayName());
            WebauthnCredentialEntity match = fixtures.createCredential(target.getId());
            fixtures.createCredential(user.getId());

            WebauthnCredentialFilterDTO filter = WebauthnCredentialFilterDTO.builder()
                    .user(UserCriteriaDTO.builder()
                            .email(email)
                            .emailMatch(StringMatchModeEnum.EXACT)
                            .build())
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(WebauthnCredentialEntity::getId).containsExactly(match.getId());
        }

        @Test
        void ignoresDeletedCredentialsByDefault() {
            fixtures.createDeletedCredential(user.getId());

            WebauthnCredentialFilterDTO filter = WebauthnCredentialFilterDTO.builder()
                    .userId(user.getId())
                    .build();

            assertThat(repository.search(filter).requireData().content()).isEmpty();
        }
    }
}