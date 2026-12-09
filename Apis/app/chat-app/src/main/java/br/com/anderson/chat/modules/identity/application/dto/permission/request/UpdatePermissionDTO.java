package br.com.anderson.chat.modules.identity.application.dto.permission.request;

import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.DESCRIPTION_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.KEY_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.KEY_OR_EMPTY_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.NAME_MAX_LENGTH;

import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record UpdatePermissionDTO(
        @NotNull
        @Min(0)
        Long version,

        @NotBlank
        @Size(max = NAME_MAX_LENGTH)
        String name,

        @Size(max = DESCRIPTION_MAX_LENGTH)
        @Nullable String description,

        @NotNull
        @PositiveOrZero
        Integer displayOrder,

        @Pattern(regexp = KEY_OR_EMPTY_REGEX, message = KEY_MESSAGE)
        @Nullable String colorKey) {

    public PermissionEntity.Details toDetails() {
        return new PermissionEntity.Details(name, description, displayOrder, colorKey);
    }
}