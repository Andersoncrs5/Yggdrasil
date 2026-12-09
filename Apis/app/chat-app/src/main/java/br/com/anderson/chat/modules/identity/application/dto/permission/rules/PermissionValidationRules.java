package br.com.anderson.chat.modules.identity.application.dto.permission.rules;

import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;

public final class PermissionValidationRules {

    public static final String CODE_REGEX = "^[a-zA-Z]+(:[a-zA-Z_]+){1,2}$";
    public static final String CODE_MESSAGE = "must be 'resource:action' or 'resource:sub:action' (letters; underscore allowed after the resource)";

    public static final String SEGMENT_REGEX = "^[a-zA-Z_:]*$";
    public static final String SEGMENT_MESSAGE = "may contain only letters, underscore or ':'";

    public static final String KEY_OR_EMPTY_REGEX = "^$|^[a-zA-Z][a-zA-Z0-9-]{0,31}$";
    public static final String KEY_MESSAGE = "must have 1 to 32 characters: letters, digits or hyphen, starting with a letter";

    public static final String KEY_TERM_REGEX = "^[a-zA-Z0-9-]*$";
    public static final String KEY_TERM_MESSAGE = "may contain only letters, digits or hyphen";

    public static final int CODE_MAX_LENGTH = PermissionEntity.CODE_MAX_LENGTH;
    public static final int NAME_MAX_LENGTH = PermissionEntity.NAME_MAX_LENGTH;
    public static final int RESOURCE_MAX_LENGTH = PermissionEntity.RESOURCE_MAX_LENGTH;
    public static final int ACTION_MAX_LENGTH = PermissionEntity.ACTION_MAX_LENGTH;
    public static final int DESCRIPTION_MAX_LENGTH = PermissionEntity.DESCRIPTION_MAX_LENGTH;
    public static final int KEY_MAX_LENGTH = 32;

    public static final int MAX_CODES_IN_FILTER = 50;
    public static final int CONTAINS_MIN_LENGTH = 3;

    private PermissionValidationRules() {
    }
}