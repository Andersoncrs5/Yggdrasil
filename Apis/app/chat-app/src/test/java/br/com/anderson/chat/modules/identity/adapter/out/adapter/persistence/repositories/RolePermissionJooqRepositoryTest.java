package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.permission.criteria.PermissionCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.role.criteria.RoleCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.rolepermission.filter.RolePermissionFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.rolepermission.filter.enums.RolePermissionIncludeEnum;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import br.com.anderson.chat.support.BaseRepositoryTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

class RolePermissionJooqRepositoryTest extends BaseRepositoryTest {

    @Autowired
    private RolePermissionJooqRepository repository;

    private UUID adminId;
    private RoleEntity role;
    private PermissionEntity permission;

    @BeforeEach
    void setUp() {
        adminId = fixtures.createUser().getId();
        role = fixtures.createRole(adminId);
        permission = fixtures.createPermission(adminId);
    }

    @Nested
    class GrantAndFind {

        @Test
        void grantsAndFindsTheActiveLink() {
            RolePermissionEntity link = fixtures.createRolePermission(role, permission);

            RolePermissionEntity found = repository
                    .findActive(role.getCode().toLowerCase(Locale.ROOT), permission.getCode().toUpperCase(Locale.ROOT))
                    .orElseThrow();

            assertThat(found.getId()).isEqualTo(link.getId());
            assertThat(found.getRoleCode()).isEqualTo(role.getCode());
            assertThat(found.getPermissionCode()).isEqualTo(permission.getCode());
            assertThat(found.isRoleLoaded()).isFalse();
            assertThat(found.isPermissionLoaded()).isFalse();
            assertThat(repository.existsActive(role.getCode(), permission.getCode())).isTrue();
        }

        @Test
        void unknownOrBlankPairReturnsEmpty() {
            assertThat(repository.findActive(role.getCode(), permission.getCode())).isEmpty();
            assertThat(repository.existsActive(" ", permission.getCode())).isFalse();
            assertThat(repository.findActive(role.getCode(), "")).isEmpty();
        }

        @Test
        void duplicateActiveLinkIsRejectedByTheUniqueIndex() {
            fixtures.createRolePermission(role, permission);
            RolePermissionEntity duplicate = fixtures.newRolePermission(role, permission);

            assertThatThrownBy(() -> repository.insert(duplicate))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void grantingAgainAfterRevokeCreatesANewLink() {
            RolePermissionEntity revoked = fixtures.createRevokedRolePermission(role, permission);

            RolePermissionEntity regranted = fixtures.createRolePermission(role, permission);

            assertThat(regranted.getId()).isNotEqualTo(revoked.getId());
            assertThat(repository.findActive(role.getCode(), permission.getCode()))
                    .get().extracting(RolePermissionEntity::getId).isEqualTo(regranted.getId());
        }

        @Test
        void listsActiveLinksByRoleAndByPermission() {
            PermissionEntity other = fixtures.createPermission(adminId);
            PermissionEntity revoked = fixtures.createPermission(adminId);
            RoleEntity otherRole = fixtures.createRole(adminId);
            fixtures.createRolePermission(role, permission);
            fixtures.createRolePermission(role, other);
            fixtures.createRevokedRolePermission(role, revoked);
            fixtures.createRolePermission(otherRole, permission);

            assertThat(repository.findAllActiveByRoleCode(role.getCode()))
                    .extracting(RolePermissionEntity::getPermissionCode)
                    .containsExactlyInAnyOrder(permission.getCode(), other.getCode());
            assertThat(repository.findAllActiveByPermissionCode(permission.getCode()))
                    .extracting(RolePermissionEntity::getRoleCode)
                    .containsExactlyInAnyOrder(role.getCode(), otherRole.getCode());
        }
    }

    @Nested
    class Revocation {

        @Test
        void revokesALinkOnlyOnce() {
            fixtures.createRolePermission(role, permission);

            assertThat(repository.revoke(role.getCode(), permission.getCode())).isTrue();
            assertThat(repository.revoke(role.getCode(), permission.getCode())).isFalse();
            assertThat(repository.existsActive(role.getCode(), permission.getCode())).isFalse();
        }

        @Test
        void revokesAllLinksOfARole() {
            PermissionEntity other = fixtures.createPermission(adminId);
            fixtures.createRolePermission(role, permission);
            fixtures.createRolePermission(role, other);

            assertThat(repository.revokeAllByRoleCode(role.getCode())).isEqualTo(2);
            assertThat(repository.findAllActiveByRoleCode(role.getCode())).isEmpty();
        }

        @Test
        void revokesAllLinksOfAPermission() {
            RoleEntity otherRole = fixtures.createRole(adminId);
            fixtures.createRolePermission(role, permission);
            fixtures.createRolePermission(otherRole, permission);

            assertThat(repository.revokeAllByPermissionCode(permission.getCode())).isEqualTo(2);
            assertThat(repository.findAllActiveByPermissionCode(permission.getCode())).isEmpty();
        }

        @Test
        void domainRevocationIsPersistedByUpdate() {
            RolePermissionEntity link = fixtures.createRevokedRolePermission(role, permission);

            RolePermissionEntity found = repository.findByIdWithDeleted(link.getId()).orElseThrow();

            assertThat(found.isActive()).isFalse();
            assertThat(found.getVersion()).isEqualTo(1);
        }
    }

    @Nested
    class Search {

        @Test
        void loadsRelationsOnlyWhenIncluded() {
            fixtures.createRolePermission(role, permission);

            RolePermissionFilterDTO withoutInclude = RolePermissionFilterDTO.builder()
                    .roleCode(role.getCode())
                    .build();
            RolePermissionFilterDTO withInclude = RolePermissionFilterDTO.builder()
                    .roleCode(role.getCode())
                    .include(Set.of(RolePermissionIncludeEnum.ROLE, RolePermissionIncludeEnum.PERMISSION))
                    .build();

            RolePermissionEntity plain = repository.search(withoutInclude).requireData().content().getFirst();
            RolePermissionEntity loaded = repository.search(withInclude).requireData().content().getFirst();

            assertThat(plain.isRoleLoaded()).isFalse();
            assertThat(plain.isPermissionLoaded()).isFalse();
            assertThat(loaded.findRole()).get().extracting(RoleEntity::getId).isEqualTo(role.getId());
            assertThat(loaded.findPermission()).get().extracting(PermissionEntity::getId).isEqualTo(permission.getId());
        }

        @Test
        void filtersByPermissionCriteria() {
            String resource = fixtures.randomResource();
            PermissionEntity target = fixtures.createPermission(adminId, resource + ":write", "Write", 0);
            fixtures.createRolePermission(role, permission);
            fixtures.createRolePermission(role, target);

            RolePermissionFilterDTO filter = RolePermissionFilterDTO.builder()
                    .roleCode(role.getCode())
                    .permission(PermissionCriteriaDTO.builder()
                            .resource(resource)
                            .resourceMatch(StringMatchModeEnum.EXACT)
                            .build())
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(RolePermissionEntity::getPermissionCode)
                    .containsExactly(target.getCode());
        }

        @Test
        void filtersByRoleCriteria() {
            RoleEntity inactiveRole = fixtures.createInactiveRole(adminId);
            fixtures.createRolePermission(role, permission);
            RolePermissionEntity onInactive = fixtures.newRolePermission(role, permission);
            dsl.insertInto(br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLE_PERMISSIONS)
                    .set(br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLE_PERMISSIONS.ROLE_CODE, inactiveRole.getCode())
                    .set(br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLE_PERMISSIONS.PERMISSION_CODE, permission.getCode())
                    .execute();

            RolePermissionFilterDTO filter = RolePermissionFilterDTO.builder()
                    .permissionCode(permission.getCode())
                    .role(RoleCriteriaDTO.builder().active(false).build())
                    .build();

            assertThat(onInactive).isNotNull();
            assertThat(repository.search(filter).requireData().content())
                    .extracting(RolePermissionEntity::getRoleCode)
                    .containsExactly(inactiveRole.getCode());
        }

        @Test
        void ignoresRevokedLinksByDefault() {
            fixtures.createRevokedRolePermission(role, permission);

            RolePermissionFilterDTO filter = RolePermissionFilterDTO.builder()
                    .roleCode(role.getCode())
                    .build();

            assertThat(repository.search(filter).requireData().content()).isEmpty();
        }
    }
}