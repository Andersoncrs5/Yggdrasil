package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLE_PERMISSIONS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USER_ROLES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.permission.filter.PermissionFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.support.BaseRepositoryTest;
import br.com.anderson.chat.support.RandomData;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

class PermissionJooqRepositoryTest extends BaseRepositoryTest {

    private static final String SYSTEM_PERMISSION = "report:review";

    @Autowired
    private PermissionJooqRepository repository;

    private void grantRoleToUser(UUID userId, String roleCode) {
        dsl.insertInto(USER_ROLES)
                .set(USER_ROLES.ID, UUID.randomUUID())
                .set(USER_ROLES.USER_ID, userId)
                .set(USER_ROLES.ROLE_CODE, roleCode)
                .execute();
    }

    private void grantPermissionToRole(String roleCode, String permissionCode) {
        dsl.insertInto(ROLE_PERMISSIONS)
                .set(ROLE_PERMISSIONS.ROLE_CODE, roleCode)
                .set(ROLE_PERMISSIONS.PERMISSION_CODE, permissionCode)
                .execute();
    }

    private void revokePermissionFromRole(String roleCode, String permissionCode) {
        dsl.update(ROLE_PERMISSIONS)
                .set(ROLE_PERMISSIONS.DELETED_AT, OffsetDateTime.now(clock))
                .where(ROLE_PERMISSIONS.ROLE_CODE.eq(roleCode))
                .and(ROLE_PERMISSIONS.PERMISSION_CODE.eq(permissionCode))
                .and(ROLE_PERMISSIONS.DELETED_AT.isNull())
                .execute();
    }

    @Nested
    class InsertEBuscas {

        @Test
        void insereComResourceEActionDerivados() {
            UUID admin = fixtures.createUser().getId();
            String resource = fixtures.randomResource();
            PermissionEntity permission = fixtures.createPermission(admin, resource + ":member:remove", "Remover membro", 4);

            PermissionEntity found = repository.findById(permission.getId()).orElseThrow();

            assertThat(found.getCode()).isEqualTo(resource + ":member:remove");
            assertThat(found.getResource()).isEqualTo(resource);
            assertThat(found.getAction()).isEqualTo("member:remove");
            assertThat(found.getName()).isEqualTo("Remover membro");
            assertThat(found.getDisplayOrder()).isEqualTo(4);
            assertThat(found.isActive()).isTrue();
            assertThat(found.isSystem()).isFalse();
            assertThat(found.getCreatedBy()).isEqualTo(admin);
            assertThat(found.getCreatedAt()).isAtSameInstantAs(permission.getCreatedAt());
        }

        @Test
        void encontraPorCodigoSemDiferenciarMaiusculas() {
            PermissionEntity permission = fixtures.createPermission();

            assertThat(repository.findByCode(permission.getCode().toUpperCase(Locale.ROOT)))
                    .get().extracting(PermissionEntity::getId).isEqualTo(permission.getId());
            assertThat(repository.findByCode("  ")).isEmpty();
            assertThat(repository.existsByCode("")).isFalse();
        }

        @Test
        void apagadaSoApareceComWithDeletedMasContinuaOcupandoOCodigo() {
            PermissionEntity permission = fixtures.createDeletedPermission(fixtures.createUser().getId());

            assertThat(repository.findByCode(permission.getCode())).isEmpty();
            assertThat(repository.findByCodeWithDeleted(permission.getCode())).isPresent();
            assertThat(repository.existsByCode(permission.getCode())).isTrue();
        }

        @Test
        void findAllByCodesNormalizaEIgnoraApagadas() {
            UUID admin = fixtures.createUser().getId();
            PermissionEntity active = fixtures.createPermission(admin);
            PermissionEntity deleted = fixtures.createDeletedPermission(admin);

            var found = repository.findAllByCodes(List.of(
                    active.getCode().toUpperCase(Locale.ROOT), deleted.getCode(), " "));

            assertThat(found).containsOnlyKeys(active.getCode());
        }

        @Test
        void findAllEffectiveTrazSoAtivasENaoApagadas() {
            UUID admin = fixtures.createUser().getId();
            PermissionEntity active = fixtures.createPermission(admin);
            PermissionEntity inactive = fixtures.createInactivePermission(admin);
            PermissionEntity deleted = fixtures.createDeletedPermission(admin);

            List<String> codes = repository.findAllEffective().stream().map(PermissionEntity::getCode).toList();

            assertThat(codes).contains(active.getCode(), SYSTEM_PERMISSION);
            assertThat(codes).doesNotContain(inactive.getCode(), deleted.getCode());
        }
    }

    @Nested
    class PermissoesEfetivas {

        @Test
        void daRoleIgnoraPermissaoInativaEVinculoRevogado() {
            UUID admin = fixtures.createUser().getId();
            RoleEntity role = fixtures.createRole(admin);
            PermissionEntity ativa = fixtures.createPermission(admin);
            PermissionEntity inativa = fixtures.createInactivePermission(admin);
            PermissionEntity revogada = fixtures.createPermission(admin);

            grantPermissionToRole(role.getCode(), ativa.getCode());
            grantPermissionToRole(role.getCode(), inativa.getCode());
            grantPermissionToRole(role.getCode(), revogada.getCode());
            revokePermissionFromRole(role.getCode(), revogada.getCode());

            assertThat(repository.findEffectiveCodesByRoleCode(role.getCode().toLowerCase(Locale.ROOT)))
                    .containsExactly(ativa.getCode());
        }

        @Test
        void doUsuarioConsideraSoRolesEfetivasESemDuplicar() {
            UserEntity user = fixtures.createUser();
            UUID admin = fixtures.createUser().getId();
            RoleEntity roleA = fixtures.createRole(admin);
            RoleEntity roleB = fixtures.createRole(admin);
            RoleEntity roleInativa = fixtures.createInactiveRole(admin);
            PermissionEntity compartilhada = fixtures.createPermission(admin);
            PermissionEntity soDaB = fixtures.createPermission(admin);
            PermissionEntity daInativa = fixtures.createPermission(admin);

            grantPermissionToRole(roleA.getCode(), compartilhada.getCode());
            grantPermissionToRole(roleB.getCode(), compartilhada.getCode());
            grantPermissionToRole(roleB.getCode(), soDaB.getCode());
            grantPermissionToRole(roleInativa.getCode(), daInativa.getCode());

            grantRoleToUser(user.getId(), roleA.getCode());
            grantRoleToUser(user.getId(), roleB.getCode());
            grantRoleToUser(user.getId(), roleInativa.getCode());

            assertThat(repository.findEffectiveCodesByUserId(user.getId()))
                    .containsExactlyInAnyOrder(compartilhada.getCode(), soDaB.getCode());
        }

        @Test
        void usuarioSemRolesNaoTemPermissoes() {
            assertThat(repository.findEffectiveCodesByUserId(fixtures.createUser().getId())).isEmpty();
            assertThat(repository.findEffectiveCodesByRoleCode(" ")).isEmpty();
        }
    }

    @Nested
    class UpdateEVersao {

        @Test
        void updateIncrementaVersao() {
            PermissionEntity permission = fixtures.createPermission();
            permission.updateDetails(new PermissionEntity.Details("Novo nome", "Nova descrição", 9, "amber-500"), fixtures.now());

            repository.update(permission);

            PermissionEntity found = repository.findById(permission.getId()).orElseThrow();
            assertThat(found.getVersion()).isEqualTo(1);
            assertThat(found.getName()).isEqualTo("Novo nome");
            assertThat(found.getDisplayOrder()).isEqualTo(9);
            assertThat(found.getColorKey()).isEqualTo("amber-500");
            assertThat(found.getCode()).isEqualTo(permission.getCode());
        }

        @Test
        void updateComVersaoDesatualizadaFalha() {
            PermissionEntity permission = fixtures.createPermission();
            PermissionEntity copiaA = repository.findById(permission.getId()).orElseThrow();
            PermissionEntity copiaB = repository.findById(permission.getId()).orElseThrow();

            copiaA.deactivate(fixtures.now());
            repository.update(copiaA);

            copiaB.updateDetails(new PermissionEntity.Details("Concorrente", null, 0, null), fixtures.now());

            assertThatThrownBy(() -> repository.update(copiaB))
                    .isInstanceOf(OptimisticLockingFailureException.class);
        }
    }

    @Nested
    class Exclusao {

        @Test
        void permissaoDeSistemaNaoEApagadaNemPorAtalho() {
            PermissionEntity system = repository.findByCode(SYSTEM_PERMISSION).orElseThrow();

            assertThat(system.isSystem()).isTrue();
            assertThat(repository.softDeleteById(system.getId(), system.getVersion())).isFalse();
            assertThat(repository.softDeleteAllByIds(List.of(system.getId()))).isZero();
            assertThat(repository.forceDeleteById(system.getId())).isFalse();
            assertThat(repository.forceDeleteAllByIds(List.of(system.getId()))).isZero();
            assertThat(repository.findByCode(SYSTEM_PERMISSION)).isPresent();
        }

        @Test
        void permissaoComumPodeSerApagadaERestaurada() {
            PermissionEntity permission = fixtures.createPermission();

            assertThat(repository.softDeleteById(permission.getId(), 0)).isTrue();
            assertThat(repository.findById(permission.getId())).isEmpty();
            assertThat(repository.restoreById(permission.getId(), 1)).isTrue();
            assertThat(repository.findById(permission.getId())).isPresent();
        }

        @Test
        void forceDeleteRemovePermissaoComum() {
            PermissionEntity permission = fixtures.createPermission();

            assertThat(repository.forceDeleteById(permission.getId())).isTrue();
            assertThat(repository.findByCodeWithDeleted(permission.getCode())).isEmpty();
        }
    }

    @Nested
    class Search {

        @Test
        void filtraPorResourceEOrdenaPorDisplayOrderPorPadrao() {
            UUID admin = fixtures.createUser().getId();
            String resource = fixtures.randomResource();
            PermissionEntity escrever = fixtures.createPermission(admin, resource + ":write", "Escrever", 2);
            PermissionEntity ler = fixtures.createPermission(admin, resource + ":read", "Ler", 1);

            PermissionFilterDTO filter = PermissionFilterDTO.builder()
                    .resource(resource)
                    .resourceMatch(StringMatchModeEnum.EXACT)
                    .build();

            Page<PermissionEntity> page = repository.search(filter).requireData();

            assertThat(page.content()).extracting(PermissionEntity::getId).containsExactly(ler.getId(), escrever.getId());
            assertThat(page.page().totalElements()).isEqualTo(2);
        }

        @Test
        void filtraPorNomeContido() {
            UUID admin = fixtures.createUser().getId();
            String token = RandomData.lowerAlnum(10);
            PermissionEntity alvo = fixtures.createPermission(admin, fixtures.randomPermissionCode(), "Moderar " + token, 0);
            fixtures.createPermission(admin);

            PermissionFilterDTO filter = PermissionFilterDTO.builder()
                    .name(token)
                    .nameMatch(StringMatchModeEnum.CONTAINS)
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(PermissionEntity::getId).containsExactly(alvo.getId());
        }

        @Test
        void filtraPelaRoleQueAConcede() {
            UUID admin = fixtures.createUser().getId();
            RoleEntity role = fixtures.createRole(admin);
            PermissionEntity concedida = fixtures.createPermission(admin);
            PermissionEntity naoConcedida = fixtures.createPermission(admin);
            grantPermissionToRole(role.getCode(), concedida.getCode());

            PermissionFilterDTO filter = PermissionFilterDTO.builder()
                    .codes(Set.of(concedida.getCode(), naoConcedida.getCode()))
                    .roleCode(role.getCode())
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(PermissionEntity::getCode).containsExactly(concedida.getCode());
        }

        @Test
        void filtraPorAtivaECriadaPeloSistema() {
            UUID admin = fixtures.createUser().getId();
            PermissionEntity custom = fixtures.createPermission(admin);
            PermissionEntity inactive = fixtures.createInactivePermission(admin);

            PermissionFilterDTO inativas = PermissionFilterDTO.builder()
                    .codes(Set.of(custom.getCode(), inactive.getCode()))
                    .active(false)
                    .build();
            PermissionFilterDTO doSistema = PermissionFilterDTO.builder()
                    .codes(Set.of(SYSTEM_PERMISSION, custom.getCode()))
                    .createdBySystem(true)
                    .build();

            assertThat(repository.search(inativas).requireData().content())
                    .extracting(PermissionEntity::getCode).containsExactly(inactive.getCode());
            assertThat(repository.search(doSistema).requireData().content())
                    .extracting(PermissionEntity::getCode).containsExactly(SYSTEM_PERMISSION);
        }

        @Test
        void ignoraApagadasPorPadrao() {
            PermissionEntity deleted = fixtures.createDeletedPermission(fixtures.createUser().getId());

            PermissionFilterDTO filter = PermissionFilterDTO.builder().codes(Set.of(deleted.getCode())).build();

            assertThat(repository.search(filter).requireData().content()).isEmpty();
        }
    }
}