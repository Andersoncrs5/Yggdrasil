package br.com.anderson.chat.modules.identity.domain.entity;

import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.result.Result;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class UserRoleEntity extends BaseEntity {

    private UUID userId;
    private String roleCode;
    private @Nullable UUID grantedBy;
    private OffsetDateTime grantedAt;

    public static Result<UserRoleEntity> grant(UUID id,
                                               UserEntity user,
                                               RoleEntity role,
                                               @Nullable UUID grantedBy,
                                               OffsetDateTime now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(now, "now");

        if (user.isDeleted()) {
            return Result.notFound("User not found");
        }
        if (role.isDeleted()) {
            return Result.notFound("Role not found");
        }
        if (!role.isActive()) {
            return Result.conflict("Role " + role.getCode() + " is inactive");
        }
        if (user.getId().equals(grantedBy)) {
            return Result.forbidden("Users cannot grant roles to themselves");
        }

        UserRoleEntity userRole = UserRoleEntity.builder()
                .id(id)
                .version(0)
                .createdAt(now)
                .updatedAt(now)
                .userId(user.getId())
                .roleCode(role.getCode())
                .grantedBy(grantedBy)
                .grantedAt(now)
                .build();

        return Result.ok(userRole);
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

    public boolean isGrantedBySystem() {
        return grantedBy == null;
    }

    public boolean assigns(UUID otherUserId, String otherRoleCode) {
        return userId.equals(otherUserId) && roleCode.equals(otherRoleCode);
    }

    @Override
    public String toString() {
        return "UserRoleEntity[id=" + id + ", userId=" + userId + ", role=" + roleCode
                + ", grantedBy=" + grantedBy + ", revoked=" + isDeleted() + "]";
    }
}