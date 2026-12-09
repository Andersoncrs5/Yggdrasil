package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules;
import br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.shared.result.Result;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

record RolePermissionCodes(String roleCode, String permissionCode) {

    static Result<RolePermissionCodes> parse(String rawRoleCode, String rawPermissionCode) {
        String roleCode = rawRoleCode.strip().toUpperCase(Locale.ROOT);
        String permissionCode = rawPermissionCode.strip().toLowerCase(Locale.ROOT);

        Map<String, List<String>> errors = new LinkedHashMap<>();

        if (roleCode.isEmpty()) {
            errors.put("roleCode", List.of("is required"));
        } else if (!RoleEntity.CODE_PATTERN.matcher(roleCode).matches()) {
            errors.put("roleCode", List.of(RoleValidationRules.CODE_MESSAGE));
        }

        if (permissionCode.isEmpty()) {
            errors.put("permissionCode", List.of("is required"));
        } else if (!PermissionEntity.CODE_PATTERN.matcher(permissionCode).matches()) {
            errors.put("permissionCode", List.of(PermissionValidationRules.CODE_MESSAGE));
        }

        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        return Result.ok(new RolePermissionCodes(roleCode, permissionCode));
    }
}