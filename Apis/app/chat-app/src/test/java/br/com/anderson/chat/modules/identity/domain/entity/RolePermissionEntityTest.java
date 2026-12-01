package br.com.anderson.chat.modules.identity.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class RolePermissionEntityTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-0000000000f1");
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime T1 = T0.plusMinutes(5);

    private static RoleEntity role() {
        return RoleEntity.create(UUID.randomUUID(), "SUPPORT",
                new RoleEntity.Details("Suporte", null, 0, null, null), ADMIN_ID, T0).requireData();
    }

    private static PermissionEntity permission() {
        return PermissionEntity.create(UUID.randomUUID(), "report:review",
                new PermissionEntity.Details("Revisar denúncias", null, 0, null), ADMIN_ID, T0).requireData();
    }

    @Nested
    class Concessao {

        @Test
        void concedeComOsCodigosDaRoleEDaPermissao() {
            Result<RolePermissionEntity> result = RolePermissionEntity.grant(ID, role(), permission(), T1);

            RolePermissionEntity link = result.requireData();
            assertThat(link.getId()).isEqualTo(ID);
            assertThat(link.getRoleCode()).isEqualTo("SUPPORT");
            assertThat(link.getPermissionCode()).isEqualTo("report:review");
            assertThat(link.getCreatedAt()).isEqualTo(T1);
            assertThat(link.getVersion()).isZero();
            assertThat(link.isActive()).isTrue();
            assertThat(link.links("SUPPORT", "report:review")).isTrue();
            assertThat(link.links("SUPPORT", "user:ban")).isFalse();
        }

        @Test
        void roleOuPermissaoApagadaViraNotFound() {
            RoleEntity deletedRole = role();
            deletedRole.delete(T0);
            PermissionEntity deletedPermission = permission();
            deletedPermission.delete(T0);

            assertThat(RolePermissionEntity.grant(ID, deletedRole, permission(), T1).getStatus()).isEqualTo(404);
            assertThat(RolePermissionEntity.grant(ID, role(), deletedPermission, T1).getStatus()).isEqualTo(404);
        }

        @Test
        void roleOuPermissaoInativaViraConflict() {
            RoleEntity inactiveRole = role();
            inactiveRole.deactivate(T0);
            PermissionEntity inactivePermission = permission();
            inactivePermission.deactivate(T0);

            assertThat(RolePermissionEntity.grant(ID, inactiveRole, permission(), T1).getStatus()).isEqualTo(409);
            assertThat(RolePermissionEntity.grant(ID, role(), inactivePermission, T1).getStatus()).isEqualTo(409);
        }
    }

    @Nested
    class Revogacao {

        @Test
        void revogaEIdempotente() {
            RolePermissionEntity link = RolePermissionEntity.grant(ID, role(), permission(), T0).requireData();

            link.revoke(T1);
            link.revoke(T1.plusMinutes(1));

            assertThat(link.isActive()).isFalse();
            assertThat(link.getDeletedAt()).isEqualTo(T1);
            assertThat(link.getUpdatedAt()).isEqualTo(T1);
        }

        @Test
        void concederDeNovoCriaOutroVinculo() {
            RoleEntity role = role();
            PermissionEntity permission = permission();
            RolePermissionEntity first = RolePermissionEntity.grant(ID, role, permission, T0).requireData();
            first.revoke(T1);

            UUID secondId = UUID.fromString("00000000-0000-0000-0000-0000000000f2");
            RolePermissionEntity second = RolePermissionEntity.grant(secondId, role, permission, T1).requireData();

            assertThat(second.getId()).isNotEqualTo(first.getId());
            assertThat(second.isActive()).isTrue();
            assertThat(first.isActive()).isFalse();
        }
    }
}