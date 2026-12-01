package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class UserRoleEntityTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000ab");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T1 = T0.plusMinutes(5);

    private static UserEntity user() {
        return UserEntity.register(USER_ID, "+5586999999999", null, "Anderson", T0).requireData();
    }

    private static RoleEntity role() {
        return RoleEntity.create(UUID.randomUUID(), "SUPPORT",
                new RoleEntity.Details("Suporte", null, 0, null, null), ADMIN_ID, T0).requireData();
    }

    @Nested
    class Concessao {

        @Test
        void atribuiRoleComQuemConcedeu() {
            Result<UserRoleEntity> result = UserRoleEntity.grant(ID, user(), role(), ADMIN_ID, T1);

            UserRoleEntity userRole = result.requireData();
            assertThat(userRole.getUserId()).isEqualTo(USER_ID);
            assertThat(userRole.getRoleCode()).isEqualTo("SUPPORT");
            assertThat(userRole.getGrantedBy()).isEqualTo(ADMIN_ID);
            assertThat(userRole.getGrantedAt()).isEqualTo(T1);
            assertThat(userRole.getCreatedAt()).isEqualTo(T1);
            assertThat(userRole.getVersion()).isZero();
            assertThat(userRole.isActive()).isTrue();
            assertThat(userRole.isGrantedBySystem()).isFalse();
            assertThat(userRole.assigns(USER_ID, "SUPPORT")).isTrue();
        }

        @Test
        void concessaoPeloSistemaTemGrantedByNulo() {
            UserRoleEntity userRole = UserRoleEntity.grant(ID, user(), role(), null, T1).requireData();

            assertThat(userRole.getGrantedBy()).isNull();
            assertThat(userRole.isGrantedBySystem()).isTrue();
        }

        @Test
        void ninguemSeConcedeUmaRole() {
            assertThat(UserRoleEntity.grant(ID, user(), role(), USER_ID, T1).getStatus()).isEqualTo(403);
        }

        @Test
        void usuarioOuRoleApagadoViraNotFound() {
            UserEntity deletedUser = user();
            deletedUser.delete(T0);
            RoleEntity deletedRole = role();
            deletedRole.delete(T0);

            assertThat(UserRoleEntity.grant(ID, deletedUser, role(), ADMIN_ID, T1).getStatus()).isEqualTo(404);
            assertThat(UserRoleEntity.grant(ID, user(), deletedRole, ADMIN_ID, T1).getStatus()).isEqualTo(404);
        }

        @Test
        void roleInativaViraConflict() {
            RoleEntity inactiveRole = role();
            inactiveRole.deactivate(T0);

            assertThat(UserRoleEntity.grant(ID, user(), inactiveRole, ADMIN_ID, T1).getStatus()).isEqualTo(409);
        }

        @Test
        void usuarioSuspensoPodeReceberRole() {
            UserEntity suspended = user();
            suspended.suspend(T0);

            assertThat(UserRoleEntity.grant(ID, suspended, role(), ADMIN_ID, T1).isSuccess()).isTrue();
        }
    }

    @Nested
    class Revogacao {

        @Test
        void revogaEIdempotente() {
            UserRoleEntity userRole = UserRoleEntity.grant(ID, user(), role(), ADMIN_ID, T0).requireData();

            userRole.revoke(T1);
            userRole.revoke(T1.plusMinutes(1));

            assertThat(userRole.isActive()).isFalse();
            assertThat(userRole.getDeletedAt()).isEqualTo(T1);
            assertThat(userRole.getUpdatedAt()).isEqualTo(T1);
        }

        @Test
        void concederDeNovoCriaOutraAtribuicao() {
            UserEntity user = user();
            RoleEntity role = role();
            UserRoleEntity first = UserRoleEntity.grant(ID, user, role, ADMIN_ID, T0).requireData();
            first.revoke(T1);

            UUID secondId = UUID.fromString("00000000-0000-0000-0000-0000000000ac");
            UserRoleEntity second = UserRoleEntity.grant(secondId, user, role, ADMIN_ID, T1).requireData();

            assertThat(second.getId()).isNotEqualTo(first.getId());
            assertThat(second.isActive()).isTrue();
            assertThat(first.isActive()).isFalse();
        }
    }
}