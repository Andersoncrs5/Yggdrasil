package br.com.anderson.chat.modules.identity.application.dto.role.response;

import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.shared.bases.dto.BaseDTO;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class RoleDTO extends BaseDTO {

    private final String code;

    private final String name;

    private final @Nullable String description;

    private final int displayOrder;

    private final boolean active;

    private final boolean system;

    private final @Nullable String iconKey;

    private final @Nullable String colorKey;

    private final @Nullable UUID createdBy;

    public static RoleDTO from(RoleEntity role) {
        Objects.requireNonNull(role, "role");
        return RoleDTO.builder()
                .id(role.getId())
                .version(role.getVersion())
                .createdAt(role.getCreatedAt())
                .updatedAt(role.getUpdatedAt())
                .deletedAt(role.getDeletedAt())
                .code(role.getCode())
                .name(role.getName())
                .description(role.getDescription())
                .displayOrder(role.getDisplayOrder())
                .active(role.isActive())
                .system(role.isSystem())
                .iconKey(role.getIconKey())
                .colorKey(role.getColorKey())
                .createdBy(role.getCreatedBy())
                .build();
    }
}