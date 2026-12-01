package br.com.anderson.chat.modules.identity.application.dto.role.rules;

import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;

public final class RoleValidationRules {

    public static final String CODE_REGEX = "^[a-zA-Z][a-zA-Z_]{1,31}$";
    public static final String CODE_MESSAGE = "must have 2 to 32 characters: letters or underscore, starting with a letter";

    public static final String CODE_TERM_REGEX = "^[a-zA-Z_]*$";
    public static final String CODE_TERM_MESSAGE = "may contain only letters or underscore";

    public static final String KEY_OR_EMPTY_REGEX = "^$|^[a-zA-Z][a-zA-Z0-9-]{0,31}$";
    public static final String KEY_MESSAGE = "must have 1 to 32 characters: letters, digits or hyphen, starting with a letter";

    public static final String KEY_TERM_REGEX = "^[a-zA-Z0-9-]*$";
    public static final String KEY_TERM_MESSAGE = "may contain only letters, digits or hyphen";

    public static final int CODE_MAX_LENGTH = 32;
    public static final int KEY_MAX_LENGTH = 32;
    public static final int NAME_MAX_LENGTH = RoleEntity.NAME_MAX_LENGTH;
    public static final int DESCRIPTION_MAX_LENGTH = RoleEntity.DESCRIPTION_MAX_LENGTH;

    public static final int MAX_CODES_IN_FILTER = 50;
    public static final int CONTAINS_MIN_LENGTH = 3;

    private RoleValidationRules() {
    }
}