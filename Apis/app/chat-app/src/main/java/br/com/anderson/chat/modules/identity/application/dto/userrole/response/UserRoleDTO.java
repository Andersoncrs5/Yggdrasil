package br.com.anderson.chat.modules.identity.application.dto.userrole.response;

import br.com.anderson.chat.modules.identity.application.dto.role.response.RoleDTO;
import br.com.anderson.chat.modules.identity.application.dto.user.response.UserDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.shared.bases.dto.BaseDTO;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class UserRoleDTO extends BaseDTO {

    private final UUID userId;

    private final String roleCode;

    private final @Nullable UUID grantedBy;

    private final OffsetDateTime grantedAt;

    private final @Nullable UserDTO user;

    private final @Nullable RoleDTO role;

    private final @Nullable UserDTO grantedByUser;

    public static UserRoleDTO from(UserRoleEntity userRole) {
        Objects.requireNonNull(userRole, "userRole");
        return UserRoleDTO.builder()
                .id(userRole.getId())
                .version(userRole.getVersion())
                .createdAt(userRole.getCreatedAt())
                .updatedAt(userRole.getUpdatedAt())
                .deletedAt(userRole.getDeletedAt())
                .userId(userRole.getUserId())
                .roleCode(userRole.getRoleCode())
                .grantedBy(userRole.getGrantedBy())
                .grantedAt(userRole.getGrantedAt())
                .user(userRole.findUser().map(u -> UserDTO.from(u, null)).orElse(null))
                .role(userRole.findRole().map(RoleDTO::from).orElse(null))
                .grantedByUser(userRole.findGrantedByUser().map(u -> UserDTO.from(u, null)).orElse(null))
                .build();
    }
}