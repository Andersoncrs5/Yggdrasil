package br.com.anderson.chat.modules.identity.adapter.out.adapter.persistence.repositories;

import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.ROLE_PERMISSIONS;
import static br.com.anderson.chat.shared.persistence.jooq.generated.Tables.USER_ROLES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.anderson.chat.modules.identity.application.dto.role.filter.RoleFilterDTO;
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

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

class RoleJooqRepositoryTest extends BaseRepositoryTest {

    private static final String SYSTEM_ROLE = "USER";
    private static final String SEED_PERMISSION = "report:review";

    @Autowired
    private RoleJooqRepository repository;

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

    @Nested
    class InsertEBuscas {

        @Test
        void insereEEncontraPeloIdEPeloCodigo() {
            RoleEntity role = fixtures.createRole();

            RoleEntity byId = repository.findById(role.getId()).orElseThrow();
            RoleEntity byCode = repository.findByCode(role.getCode().toLowerCase(Locale.ROOT)).orElseThrow();

            assertThat(byId.getCode()).isEqualTo(role.getCode());
            assertThat(byId.getName()).isEqualTo(role.getName());
            assertThat(byId.isActive()).isTrue();
            assertThat(byId.isSystem()).isFalse();
            assertThat(byId.getCreatedBy()).isEqualTo(role.getCreatedBy());
            assertThat(byId.getCreatedAt()).isAtSameInstantAs(role.getCreatedAt());
            assertThat(byCode.getId()).isEqualTo(role.getId());
        }

        @Test
        void codigoInexistenteOuEmBranco() {
            assertThat(repository.findByCode(fixtures.randomRoleCode())).isEmpty();
            assertThat(repository.findByCode("  ")).isEmpty();
            assertThat(repository.existsByCode("")).isFalse();
        }

        @Test
        void apagadaSoApareceComWithDeletedMasContinuaOcupandoOCodigo() {
            RoleEntity role = fixtures.createDeletedRole(fixtures.createUser().getId());

            assertThat(repository.findByCode(role.getCode())).isEmpty();
            assertThat(repository.findByCodeWithDeleted(role.getCode())).isPresent();
            assertThat(repository.existsByCode(role.getCode())).isTrue();
        }

        @Test
        void findAllByCodesNormalizaEIgnoraApagadas() {
            UUID admin = fixtures.createUser().getId();
            RoleEntity active = fixtures.createRole(admin);
            RoleEntity deleted = fixtures.createDeletedRole(admin);

            var found = repository.findAllByCodes(List.of(
                    active.getCode().toLowerCase(Locale.ROOT), deleted.getCode(), "  "));

            assertThat(found).containsOnlyKeys(active.getCode());
        }

        @Test
        void findAllEffectiveTrazSoAtivasENaoApagadas() {
            UUID admin = fixtures.createUser().getId();
            RoleEntity active = fixtures.createRole(admin);
            RoleEntity inactive = fixtures.createInactiveRole(admin);
            RoleEntity deleted = fixtures.createDeletedRole(admin);

            List<String> codes = repository.findAllEffective().stream().map(RoleEntity::getCode).toList();

            assertThat(codes).contains(active.getCode(), SYSTEM_ROLE);
            assertThat(codes).doesNotContain(inactive.getCode(), deleted.getCode());
        }

        @Test
        void findEffectiveByUserIdTrazAsRolesAtivasDoUsuarioEmOrdem() {
            UserEntity user = fixtures.createUser();
            UUID admin = fixtures.createUser().getId();
            RoleEntity segunda = fixtures.createRole(admin, "Segunda", 2);
            RoleEntity primeira = fixtures.createRole(admin, "Primeira", 1);
            RoleEntity inativa = fixtures.createInactiveRole(admin);

            grantRoleToUser(user.getId(), segunda.getCode());
            grantRoleToUser(user.getId(), primeira.getCode());
            grantRoleToUser(user.getId(), inativa.getCode());

            assertThat(repository.findEffectiveByUserId(user.getId()))
                    .extracting(RoleEntity::getCode)
                    .containsExactly(primeira.getCode(), segunda.getCode());
        }
    }

    @Nested
    class UpdateEVersao {

        @Test
        void updateIncrementaVersao() {
            RoleEntity role = fixtures.createRole();
            role.updateDetails(new RoleEntity.Details("Suporte N2", "Nova descrição", 7, "headset", "blue-500"), fixtures.now());

            repository.update(role);

            RoleEntity found = repository.findById(role.getId()).orElseThrow();
            assertThat(found.getVersion()).isEqualTo(1);
            assertThat(found.getName()).isEqualTo("Suporte N2");
            assertThat(found.getDisplayOrder()).isEqualTo(7);
            assertThat(found.getIconKey()).isEqualTo("headset");
            assertThat(found.getColorKey()).isEqualTo("blue-500");
        }

        @Test
        void updateGravaDesativacao() {
            RoleEntity role = fixtures.createInactiveRole(fixtures.createUser().getId());

            assertThat(repository.findById(role.getId()).orElseThrow().isActive()).isFalse();
        }

        @Test
        void updateComVersaoDesatualizadaFalha() {
            RoleEntity role = fixtures.createRole();
            RoleEntity copiaA = repository.findById(role.getId()).orElseThrow();
            RoleEntity copiaB = repository.findById(role.getId()).orElseThrow();

            copiaA.deactivate(fixtures.now());
            repository.update(copiaA);

            copiaB.updateDetails(new RoleEntity.Details("Concorrente", null, 0, null, null), fixtures.now());

            assertThatThrownBy(() -> repository.update(copiaB))
                    .isInstanceOf(OptimisticLockingFailureException.class);
        }
    }

    @Nested
    class Exclusao {

        @Test
        void roleDeSistemaNaoEApagadaNemPorAtalho() {
            RoleEntity system = repository.findByCode(SYSTEM_ROLE).orElseThrow();

            assertThat(system.isSystem()).isTrue();
            assertThat(repository.softDeleteById(system.getId(), system.getVersion())).isFalse();
            assertThat(repository.softDeleteAllByIds(List.of(system.getId()))).isZero();
            assertThat(repository.forceDeleteById(system.getId())).isFalse();
            assertThat(repository.forceDeleteAllByIds(List.of(system.getId()))).isZero();
            assertThat(repository.findByCode(SYSTEM_ROLE)).isPresent();
        }

        @Test
        void roleComumPodeSerApagadaERestaurada() {
            RoleEntity role = fixtures.createRole();

            assertThat(repository.softDeleteById(role.getId(), 0)).isTrue();
            assertThat(repository.findById(role.getId())).isEmpty();
            assertThat(repository.restoreById(role.getId(), 1)).isTrue();
            assertThat(repository.findById(role.getId())).isPresent();
        }

        @Test
        void forceDeleteRemoveRoleComum() {
            RoleEntity role = fixtures.createRole();

            assertThat(repository.forceDeleteById(role.getId())).isTrue();
            assertThat(repository.findByCodeWithDeleted(role.getCode())).isEmpty();
        }
    }

    @Nested
    class Search {

        @Test
        void filtraPorNomeEOrdenaPorDisplayOrderPorPadrao() {
            UUID admin = fixtures.createUser().getId();
            String token = RandomData.lowerAlnum(10);
            RoleEntity b = fixtures.createRole(admin, "Beta " + token, 5);
            RoleEntity a = fixtures.createRole(admin, "Alfa " + token, 3);

            RoleFilterDTO filter = RoleFilterDTO.builder()
                    .name(token)
                    .nameMatch(StringMatchModeEnum.CONTAINS)
                    .build();

            Page<RoleEntity> page = repository.search(filter).requireData();

            assertThat(page.content()).extracting(RoleEntity::getId).containsExactly(a.getId(), b.getId());
            assertThat(page.page().totalElements()).isEqualTo(2);
        }

        @Test
        void filtraPorCodigosEAtiva() {
            UUID admin = fixtures.createUser().getId();
            RoleEntity active = fixtures.createRole(admin);
            RoleEntity inactive = fixtures.createInactiveRole(admin);

            RoleFilterDTO filter = RoleFilterDTO.builder()
                    .codes(Set.of(active.getCode(), inactive.getCode()))
                    .active(false)
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(RoleEntity::getCode)
                    .containsExactly(inactive.getCode());
        }

        @Test
        void filtraPorCriadaPeloSistema() {
            RoleEntity custom = fixtures.createRole();

            RoleFilterDTO soSistema = RoleFilterDTO.builder()
                    .codes(Set.of(SYSTEM_ROLE, custom.getCode()))
                    .createdBySystem(true)
                    .build();
            RoleFilterDTO soCriadas = RoleFilterDTO.builder()
                    .codes(Set.of(SYSTEM_ROLE, custom.getCode()))
                    .createdBySystem(false)
                    .build();

            assertThat(repository.search(soSistema).requireData().content())
                    .extracting(RoleEntity::getCode).containsExactly(SYSTEM_ROLE);
            assertThat(repository.search(soCriadas).requireData().content())
                    .extracting(RoleEntity::getCode).containsExactly(custom.getCode());
        }

        @Test
        void filtraPelaPermissaoConcedida() {
            UUID admin = fixtures.createUser().getId();
            RoleEntity comPermissao = fixtures.createRole(admin);
            RoleEntity semPermissao = fixtures.createRole(admin);
            grantPermissionToRole(comPermissao.getCode(), SEED_PERMISSION);

            RoleFilterDTO filter = RoleFilterDTO.builder()
                    .codes(Set.of(comPermissao.getCode(), semPermissao.getCode()))
                    .permissionCode(SEED_PERMISSION)
                    .build();

            assertThat(repository.search(filter).requireData().content())
                    .extracting(RoleEntity::getCode)
                    .containsExactly(comPermissao.getCode());
        }

        @Test
        void ignoraApagadasPorPadrao() {
            RoleEntity deleted = fixtures.createDeletedRole(fixtures.createUser().getId());

            RoleFilterDTO filter = RoleFilterDTO.builder().codes(Set.of(deleted.getCode())).build();

            assertThat(repository.search(filter).requireData().content()).isEmpty();
        }
    }
}