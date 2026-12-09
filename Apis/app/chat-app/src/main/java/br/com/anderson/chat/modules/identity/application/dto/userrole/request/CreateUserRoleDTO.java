package br.com.anderson.chat.modules.identity.application.dto.userrole.request;

import br.com.anderson.chat.modules.identity.application.dto.userrole.rules.UserRoleValidationRules;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;

public record CreateUserRoleDTO(

        @NotNull(message = UserRoleValidationRules.USER_ID_REQUIRED_MESSAGE)
        @Nullable UUID userId,

        @NotBlank(message = UserRoleValidationRules.ROLE_CODE_REQUIRED_MESSAGE)
        @Pattern(regexp = UserRoleValidationRules.ROLE_CODE_REGEX, message = UserRoleValidationRules.ROLE_CODE_MESSAGE)
        @Nullable String roleCode
) {

    public CreateUserRoleDTO {
        if (roleCode != null) {
            roleCode = roleCode.strip().toUpperCase(Locale.ROOT);
        }
    }
}