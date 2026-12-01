package br.com.anderson.chat.modules.identity.application.dto.role.request;

import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.CODE_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.CODE_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.DESCRIPTION_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.KEY_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.KEY_OR_EMPTY_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.NAME_MAX_LENGTH;

import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record CreateRoleDTO(

        @NotBlank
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
        @Nullable String iconKey,

        @Pattern(regexp = KEY_OR_EMPTY_REGEX, message = KEY_MESSAGE)
        @Nullable String colorKey) {

    public int displayOrderOrDefault() {
        return displayOrder == null ? 0 : displayOrder;
    }

    public RoleEntity.Details toDetails() {
        return new RoleEntity.Details(name, description, displayOrderOrDefault(), iconKey, colorKey);
    }
}