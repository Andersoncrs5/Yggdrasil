package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USER_ROLES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.role.criteria.RoleCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.UserRoleFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.enums.UserRoleIncludeEnum;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import br.com.anderson.chat.support.BaseRepositoryTest;
import br.com.anderson.chat.support.RandomData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

class UserRoleJooqRepositoryTest extends BaseRepositoryTest {

    private static final String SYSTEM_ROLE = "USER";

    @Autowired
    private UserRoleJooqRepository repository;

    private UserEntity admin;
    private UserEntity user;
    private RoleEntity role;

    @BeforeEach
    void setUp() {
        admin = fixtures.createUser();
        user = fixtures.createUser();
        role = fixtures.createRole(admin.getId());
    }

    private void grantSystemRoleDirectly(UUID userId) {
        dsl.insertInto(USER_ROLES)
                .set(USER_ROLES.ID, UUID.randomUUID())
                .set(USER_ROLES.USER_ID, userId)
                .set(USER_ROLES.ROLE_CODE, SYSTEM_ROLE)
                .execute();
    }

    @Nested
    class GrantAndFind {

        @Test
        void grantsAndFindsTheActiveAssignment() {
            UserRoleEntity userRole = fixtures.createUserRole(user, role, admin.getId());

            UserRoleEntity found = repository.findActive(user.getId(), role.getCode().toLowerCase(Locale.ROOT)).orElseThrow();

            assertThat(found.getId()).isEqualTo(userRole.getId());
            assertThat(found.getUserId()).isEqualTo(user.getId());
            assertThat(found.getRoleCode()).isEqualTo(role.getCode());
            assertThat(found.getGrantedBy()).isEqualTo(admin.getId());
            assertThat(found.getGrantedAt()).isAtSameInstantAs(userRole.getGrantedAt());
            assertThat(found.isUserLoaded()).isFalse();
            assertThat(found.isRoleLoaded()).isFalse();
            assertThat(repository.existsActive(user.getId(), role.getCode())).isTrue();
        }

        @Test
        void systemGrantHasNoGrantedBy() {
            UserRoleEntity userRole = fixtures.createUserRole(user, role, null);

            UserRoleEntity found = repository.findById(userRole.getId()).orElseThrow();

            assertThat(found.getGrantedBy()).isNull();
            assertThat(found.isGrantedBySystem()).isTrue();
        }

        @Test
        void unknownOrBlankPairReturnsEmpty() {
            assertThat(repository.findActive(user.getId(), role.getCode())).isEmpty();
            assertThat(repository.existsActive(user.getId(), " ")).isFalse();
        }

        @Test
        void duplicateActiveAssignmentIsRejectedByTheUniqueIndex() {
            fixtures.createUserRole(user, role, admin.getId());
            UserRoleEntity duplicate = fixtures.newUserRole(user, role, admin.getId());

            assertThatThrownBy(() -> repository.insert(duplicate))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void grantingAgainAfterRevokeCreatesANewAssignment() {
            UserRoleEntity revoked = fixtures.createRevokedUserRole(user, role, admin.getId());

            UserRoleEntity regranted = fixtures.createUserRole(user, role, admin.getId());

            assertThat(regranted.getId()).isNotEqualTo(revoked.getId());
            assertThat(repository.findActive(user.getId(), role.getCode()))
                    .get().extracting(UserRoleEntity::getId).isEqualTo(regranted.getId());
        }

        @Test
        void listsActiveAssignmentsByUserAndByRole() {
            RoleEntity other = fixtures.createRole(admin.getId());
            RoleEntity revokedRole = fixtures.createRole(admin.getId());
            UserEntity otherUser = fixtures.createUser();
            fixtures.createUserRole(user, role, admin.getId());
            fixtures.createUserRole(user, other, admin.getId());
            fixtures.createRevokedUserRole(user, revokedRole, admin.getId());
            fixtures.createUserRole(otherUser, role, admin.getId());

            assertThat(repository.findAllActiveByUserId(user.getId()))
                    .extracting(UserRoleEntity::getRoleCode)
                    .containsExactlyInAnyOrder(role.getCode(), other.getCode());
            assertThat(repository.findAllActiveByRoleCode(role.getCode()))
                    .extracting(UserRoleEntity::getUserId)
                    .containsExactlyInAnyOrder(user.getId(), otherUser.getId());
        }

        @Test
        void countIgnoresRevokedAssignmentsAndDeletedUsers() {
            UserEntity deletedUser = fixtures.createUser();
            UserEntity revokedUser = fixtures.createUser();
            fixtures.createUserRole(user, role, admin.getId());
            fixtures.createUserRole(deletedUser, role, admin.getId());
            fixtures.createRevokedUserRole(revokedUser, role, admin.getId());
            deletedUser.delete(fixtures.now());
            fixtures.updateUser(deletedUser);

            assertThat(repository.countActiveByRoleCode(role.getCode())).isEqualTo(1);
            assertThat(repository.countActiveByRoleCode(" ")).isZero();
        }
    }

    @Nested
    class Revocation {

        @Test
        void revokesAnAssignmentOnlyOnce() {
            fixtures.createUserRole(user, role, admin.getId());

            assertThat(repository.revoke(user.getId(), role.getCode())).isTrue();
            assertThat(repository.revoke(user.getId(), role.getCode())).isFalse();
            assertThat(repository.existsActive(user.getId(), role.getCode())).isFalse();
        }

        @Test
        void revokesAllAssignmentsOfAUser() {
            RoleEntity other = fixtures.createRole(admin.getId());
            fixtures.createUserRole(user, role, admin.getId());
            fixtures.createUserRole(user, other, admin.getId());

            assertThat(repository.revokeAllByUserId(user.getId())).isEqualTo(2);
            assertThat(repository.findAllActiveByUserId(user.getId())).isEmpty();
        }

        @Test
        void revokesAllAssignmentsOfARole() {
            UserEntity otherUser = fixtures.createUser();
            fixtures.createUserRole(user, role, admin.getId());
            fixtures.createUserRole(otherUser, role, admin.getId());

            assertThat(repository.revokeAllByRoleCode(role.getCode())).isEqualTo(2);
            assertThat(repository.findAllActiveByRoleCode(role.getCode())).isEmpty();
        }

        @Test
        void domainRevocationIsPersistedByUpdate() {
            UserRoleEntity userRole = fixtures.createRevokedUserRole(user, role, admin.getId());

            UserRoleEntity found = repository.findByIdWithDeleted(userRole.getId()).orElseThrow();

            assertThat(found.isActive()).isFalse();
            assertThat(found.getVersion()).isEqualTo(1);
        }
    }

    @Nested
    class Search {

        @Test
        void loadsRelationsOnlyWhenIncluded() {
            fixtures.createUserRole(user, role, admin.getId());

            UserRoleFilterDTO plainFilter = UserRoleFilterDTO.builder()
                    .userId(user.getId())
                    .build();
            UserRoleFilterDTO fullFilter = UserRoleFilterDTO.builder()
                    .userId(user.getId())
                    .include(Set.of(UserRoleIncludeEnum.USER, UserRoleIncludeEnum.ROLE, UserRoleIncludeEnum.GRANTED_BY))
                    .build();

            UserRoleEntity plain = repository.search(plainFilter).requireData().content().getFirst();
            UserRoleEntity full = repository.search(fullFilter).requireData().content().getFirst();

            assertThat(plain.isUserLoaded()).isFalse();
            assertThat(plain.isRoleLoaded()).isFalse();
            assertThat(full.findUser()).get().extracting(UserEntity::getId).isEqualTo(user.getId());
            assertThat(full.findRole()).get().extracting(RoleEntity::getCode).isEqualTo(role.getCode());
            assertThat(full.findGrantedByUser()).get().extracting(UserEntity::getId).isEqualTo(admin.getId());
        }

        @Test
        void systemGrantHasNoGrantedByUserEvenWhenIncluded() {
            fixtures.createUserRole(user, role, null);

            UserRoleFilterDTO filter = UserRoleFilterDTO.builder()
                    .userId(user.getId())
                    .include(Set.of(UserRoleIncludeEnum.GRANTED_BY))
                    .build();

            UserRoleEntity found = repository.search(filter).requireData().content().getFirst();

            assertThat(found.findGrantedByUser()).isEmpty();
        }

        @Test
        void filtersByGrantedBySystem() {
            RoleEntity other = fixtures.createRole(admin.getId());
            UserRoleEntity bySystem = fixtures.createUserRole(user, role, null);
            fixtures.createUserRole(user, other, admin.getId());

            UserRoleFilterDTO filter = UserRoleFilterDTO.builder()
                    .userId(user.getId())
                    .grantedBySystem(true)
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(UserRoleEntity::getId).containsExactly(bySystem.getId());
        }

        @Test
        void filtersByUserCriteria() {
            String token = RandomData.lowerAlnum(10);
            UserEntity target = fixtures.createUser(RandomData.phone(), null, "Target " + token);
            fixtures.createUserRole(target, role, admin.getId());
            fixtures.createUserRole(user, role, admin.getId());

            UserRoleFilterDTO filter = UserRoleFilterDTO.builder()
                    .roleCode(role.getCode())
                    .user(UserCriteriaDTO.builder()
                            .displayName(token)
                            .displayNameMatch(StringMatchModeEnum.CONTAINS)
                            .build())
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(UserRoleEntity::getUserId).containsExactly(target.getId());
        }

        @Test
        void filtersByRoleCriteria() {
            fixtures.createUserRole(user, role, admin.getId());
            grantSystemRoleDirectly(user.getId());

            UserRoleFilterDTO filter = UserRoleFilterDTO.builder()
                    .userId(user.getId())
                    .role(RoleCriteriaDTO.builder().system(true).build())
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(UserRoleEntity::getRoleCode).containsExactly(SYSTEM_ROLE);
        }

        @Test
        void ignoresRevokedAssignmentsByDefault() {
            fixtures.createRevokedUserRole(user, role, admin.getId());

            UserRoleFilterDTO filter = UserRoleFilterDTO.builder()
                    .userId(user.getId())
                    .build();

            assertThat(repository.search(filter).requireData().content()).isEmpty();
        }
    }
}