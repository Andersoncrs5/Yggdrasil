package br.com.anderson.chat.modules.identity.application.dto.user.request;

import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.AVATAR_KEY_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.BIO_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.DISPLAY_NAME_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.USERNAME_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.USERNAME_OR_EMPTY_REGEX;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record UpdateUserDTO(

        @NotNull
        @Min(0)
        Long version,

        @Size(max = DISPLAY_NAME_MAX_LENGTH)
        @Nullable String displayName,

        @Pattern(regexp = USERNAME_OR_EMPTY_REGEX, message = USERNAME_MESSAGE)
        @Nullable String username,

        @Size(max = BIO_MAX_LENGTH)
        @Nullable String bio,

        @Size(max = AVATAR_KEY_MAX_LENGTH)
        @Nullable String avatarKey) {

    @AssertTrue(message = "displayName cannot be blank")
    public boolean isDisplayNameValid() {
        return displayName == null || !displayName.isBlank();
    }

    @AssertTrue(message = "at least one field must be informed")
    public boolean isAnyFieldPresent() {
        return displayName != null || username != null || bio != null || avatarKey != null;
    }

    public boolean removesUsername() {
        return username != null && username.isEmpty();
    }

    public boolean removesBio() {
        return bio != null && bio.isEmpty();
    }

    public boolean removesAvatar() {
        return avatarKey != null && avatarKey.isEmpty();
    }
}