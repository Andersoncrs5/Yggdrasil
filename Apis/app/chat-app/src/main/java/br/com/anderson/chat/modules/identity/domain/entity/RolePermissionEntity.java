package br.com.anderson.chat.modules.identity.domain.entity;

import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.result.Result;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Getter
@SuperBuilder
public class RolePermissionEntity extends BaseEntity {

    private String roleCode;
    private String permissionCode;

    @Getter(AccessLevel.NONE)
    private @Nullable RoleEntity role;

    @Getter(AccessLevel.NONE)
    private @Nullable PermissionEntity permission;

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
                .role(role)
                .permission(permission)
                .build();

        return Result.ok(link);
    }

    public void revoke(OffsetDateTime now) {
        Objects.requireNonNull(now, "now");
        if (!isDeleted()) {
            softDelete(now);
        }
    }

    public Optional<RoleEntity> findRole() {
        return Optional.ofNullable(role);
    }

    public Optional<PermissionEntity> findPermission() {
        return Optional.ofNullable(permission);
    }

    public boolean isRoleLoaded() {
        return role != null;
    }

    public boolean isPermissionLoaded() {
        return permission != null;
    }

    public void attachRole(RoleEntity loaded) {
        Objects.requireNonNull(loaded, "loaded");
        if (!loaded.getCode().equals(roleCode)) {
            throw new IllegalArgumentException("Role " + loaded.getCode() + " does not belong to this link");
        }
        this.role = loaded;
    }

    public void attachPermission(PermissionEntity loaded) {
        Objects.requireNonNull(loaded, "loaded");
        if (!loaded.getCode().equals(permissionCode)) {
            throw new IllegalArgumentException("Permission " + loaded.getCode() + " does not belong to this link");
        }
        this.permission = loaded;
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