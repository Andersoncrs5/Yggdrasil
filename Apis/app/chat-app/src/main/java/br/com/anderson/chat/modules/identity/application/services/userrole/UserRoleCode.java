package br.com.anderson.chat.modules.identity.application.services.userrole;

import br.com.anderson.chat.modules.identity.application.dto.userrole.rules.UserRoleValidationRules;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.shared.result.Result;

import java.util.List;
import java.util.Locale;
import java.util.Map;

final class UserRoleCode {

    private UserRoleCode() {
    }

    static Result<String> parse(String rawRoleCode) {
        String roleCode = rawRoleCode.strip().toUpperCase(Locale.ROOT);

        if (roleCode.isEmpty()) {
            return Result.validation(Map.of("roleCode", List.of("is required")));
        }
        if (!RoleEntity.CODE_PATTERN.matcher(roleCode).matches()) {
            return Result.validation(Map.of("roleCode", List.of(UserRoleValidationRules.ROLE_CODE_MESSAGE)));
        }

        return Result.ok(roleCode);
    }
}