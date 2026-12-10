package br.com.anderson.chat.modules.identity.application.dto.webauthn.rules;

import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;

public final class WebauthnValidationRules {

    public static final int LABEL_MAX_LENGTH = WebauthnCredentialEntity.LABEL_MAX_LENGTH;
    public static final int DISPLAY_NAME_MAX_LENGTH = UserEntity.DISPLAY_NAME_MAX_LENGTH;
    public static final int EMAIL_MAX_LENGTH = UserEntity.EMAIL_MAX_LENGTH;
    public static final int IDENTIFIER_MAX_LENGTH = UserEntity.EMAIL_MAX_LENGTH;
    public static final int DEVICE_NAME_MAX_LENGTH = DeviceEntity.NAME_MAX_LENGTH;
    public static final int APP_VERSION_MAX_LENGTH = DeviceEntity.APP_VERSION_MAX_LENGTH;
    public static final String PHONE_REGEX = "^\\+[1-9][0-9]{7,14}$";

    private WebauthnValidationRules() {
    }
}