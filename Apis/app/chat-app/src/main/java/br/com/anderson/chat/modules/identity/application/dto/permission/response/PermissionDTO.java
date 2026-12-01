package br.com.anderson.chat.modules.identity.application.dto.permission.response;

import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.shared.bases.dto.BaseDTO;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class PermissionDTO extends BaseDTO {

    private final String code;

    private final String name;

    private final String resource;

    private final String action;

    private final @Nullable String colorKey;

    private final @Nullable String description;

    private final int displayOrder;

    private final boolean active;

    private final boolean system;

    private final @Nullable UUID createdBy;

    public static PermissionDTO from(PermissionEntity permission) {
        Objects.requireNonNull(permission, "permission");
        return PermissionDTO.builder()
                .id(permission.getId())
                .version(permission.getVersion())
                .createdAt(permission.getCreatedAt())
                .updatedAt(permission.getUpdatedAt())
                .deletedAt(permission.getDeletedAt())
                .code(permission.getCode())
                .name(permission.getName())
                .resource(permission.getResource())
                .action(permission.getAction())
                .colorKey(permission.getColorKey())
                .description(permission.getDescription())
                .displayOrder(permission.getDisplayOrder())
                .active(permission.isActive())
                .system(permission.isSystem())
                .createdBy(permission.getCreatedBy())
                .build();
    }
}