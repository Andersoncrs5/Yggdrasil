package br.com.anderson.chat.modules.identity.application.dto.userrole.rules;

import br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules;

public final class UserRoleValidationRules {

    public static final String ROLE_CODE_REGEX = RoleValidationRules.CODE_REGEX;
    public static final String ROLE_CODE_MESSAGE = RoleValidationRules.CODE_MESSAGE;

    public static final String USER_ID_REQUIRED_MESSAGE = "userId is required";
    public static final String ROLE_CODE_REQUIRED_MESSAGE = "roleCode is required";

    public static final String GRANTED_AT_RANGE_MESSAGE = "grantedAtMin must be before or equal to grantedAtMax";
    public static final String GRANTED_BY_CONSISTENCY_MESSAGE = "grantedBy cannot be combined with grantedBySystem=true";

    private UserRoleValidationRules() {
    }
}