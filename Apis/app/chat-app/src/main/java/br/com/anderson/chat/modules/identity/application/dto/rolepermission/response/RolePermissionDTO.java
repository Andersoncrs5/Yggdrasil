package br.com.anderson.chat.modules.identity.application.dto.rolepermission.response;

import br.com.anderson.chat.modules.identity.application.dto.permission.response.PermissionDTO;
import br.com.anderson.chat.modules.identity.application.dto.role.response.RoleDTO;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.shared.bases.dto.BaseDTO;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

@Getter
@SuperBuilder
public class RolePermissionDTO extends BaseDTO {

    private final String roleCode;

    private final String permissionCode;

    private final @Nullable RoleDTO role;

    private final @Nullable PermissionDTO permission;

    public static RolePermissionDTO from(RolePermissionEntity link) {
        Objects.requireNonNull(link, "link");
        return RolePermissionDTO.builder()
                .id(link.getId())
                .version(link.getVersion())
                .createdAt(link.getCreatedAt())
                .updatedAt(link.getUpdatedAt())
                .deletedAt(link.getDeletedAt())
                .roleCode(link.getRoleCode())
                .permissionCode(link.getPermissionCode())
                .role(link.findRole().map(RoleDTO::from).orElse(null))
                .permission(link.findPermission().map(PermissionDTO::from).orElse(null))
                .build();
    }
}