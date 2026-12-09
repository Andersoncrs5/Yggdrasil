package br.com.anderson.chat.modules.identity.application.dto.device.rules;

public final class DeviceValidationRules {

    public static final int NAME_MAX_LENGTH = 64;
    public static final int PUSH_TOKEN_MAX_LENGTH = 512;
    public static final int APP_VERSION_MAX_LENGTH = 32;

    public static final String VERSION_REQUIRED_MESSAGE = "version is required";
    public static final String PROVIDER_REQUIRED_MESSAGE = "provider is required";
    public static final String TOKEN_REQUIRED_MESSAGE = "token is required";

    private DeviceValidationRules() {
    }
}