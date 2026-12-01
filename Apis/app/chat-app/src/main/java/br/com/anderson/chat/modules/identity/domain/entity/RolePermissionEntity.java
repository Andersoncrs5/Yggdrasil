package br.com.anderson.chat.modules.identity.domain.entity;

import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.result.Result;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class RolePermissionEntity extends BaseEntity {

    private String roleCode;
    private String permissionCode;

    // ---------------------------------------------------------------------------------
    // Concessão
    // ---------------------------------------------------------------------------------

    public static Result<RolePermissionEntity> grant(UUID id,
                                                     RoleEntity role,
                                                     PermissionEntity permission,
                                                     OffsetDateTime now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(permission, "permission");
        Objects.requireNonNull(now, "now");

        if (role.isDeleted()) {
            return Result.notFound("Role not found");
        }
        if (permission.isDeleted()) {
            return Result.notFound("Permission not found");
        }
        if (!role.isActive()) {
            return Result.conflict("Role " + role.getCode() + " is inactive");
        }
        if (!permission.isActive()) {
            return Result.conflict("Permission " + permission.getCode() + " is inactive");
        }

        RolePermissionEntity link = RolePermissionEntity.builder()
                .id(id)
                .version(0)
                .createdAt(now)
                .updatedAt(now)
                .roleCode(role.getCode())
                .permissionCode(permission.getCode())
                .build();

        return Result.ok(link);
    }

    public void revoke(OffsetDateTime now) {
        Objects.requireNonNull(now, "now");
        if (!isDeleted()) {
            softDelete(now);
        }
    }
    public boolean isActive() {
        return !isDeleted();
    }

    public boolean links(String otherRoleCode, String otherPermissionCode) {
        return roleCode.equals(otherRoleCode) && permissionCode.equals(otherPermissionCode);
    }

    @Override
    public String toString() {
        return "RolePermissionEntity[id=" + id + ", role=" + roleCode + ", permission=" + permissionCode
                + ", revoked=" + isDeleted() + "]";
    }
}