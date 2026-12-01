package br.com.anderson.chat.modules.identity.application.dto.permission.request;

import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CODE_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CODE_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CODE_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.DESCRIPTION_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.KEY_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.KEY_OR_EMPTY_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.NAME_MAX_LENGTH;

import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record CreatePermissionDTO(

        @NotBlank
        @Size(max = CODE_MAX_LENGTH)
        @Pattern(regexp = CODE_REGEX, message = CODE_MESSAGE)
        String code,

        @NotBlank
        @Size(max = NAME_MAX_LENGTH)
        String name,

        @Size(max = DESCRIPTION_MAX_LENGTH)
        @Nullable String description,

        @PositiveOrZero
        @Nullable Integer displayOrder,

        @Pattern(regexp = KEY_OR_EMPTY_REGEX, message = KEY_MESSAGE)
        @Nullable String colorKey) {

    public int displayOrderOrDefault() {
        return displayOrder == null ? 0 : displayOrder;
    }

    public PermissionEntity.Details toDetails() {
        return new PermissionEntity.Details(name, description, displayOrderOrDefault(), colorKey);
    }
}