package br.com.anderson.chat.modules.identity.application.dto.user.rules;

import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;

public final class UserValidationRules {

    public static final String PHONE_REGEX = "^\\+[1-9][0-9]{7,14}$";
    public static final String PHONE_MESSAGE = "must be in E.164 format, e.g. +5586999999999";

    public static final String USERNAME_REGEX = "^[a-zA-Z0-9_]{5,32}$";
    public static final String USERNAME_OR_EMPTY_REGEX = "^$|^[a-zA-Z0-9_]{5,32}$";
    public static final String USERNAME_MESSAGE = "must have 5 to 32 characters: letters, digits or underscore";

    public static final int USERNAME_MAX_LENGTH = 32;
    public static final int EMAIL_MAX_LENGTH = UserEntity.EMAIL_MAX_LENGTH;
    public static final int DISPLAY_NAME_MAX_LENGTH = UserEntity.DISPLAY_NAME_MAX_LENGTH;
    public static final int BIO_MAX_LENGTH = UserEntity.BIO_MAX_LENGTH;
    public static final int AVATAR_KEY_MAX_LENGTH = UserEntity.AVATAR_KEY_MAX_LENGTH;

    private UserValidationRules() {
    }
}