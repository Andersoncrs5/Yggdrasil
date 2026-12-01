package br.com.anderson.chat.modules.identity.application.dto.user.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.*;


public record CreateUserDTO(

        @Pattern(regexp = PHONE_REGEX, message = PHONE_MESSAGE)
        @Nullable String phone,

        @Email
        @Size(max = EMAIL_MAX_LENGTH)
        @Nullable String email,

        @NotBlank
        @Size(max = DISPLAY_NAME_MAX_LENGTH)
        String displayName) {

    @AssertTrue(message = "phone or email is required")
    public boolean isContactPresent() {
        return hasText(phone) || hasText(email);
    }

    private static boolean hasText(@Nullable String value) {
        return value != null && !value.isBlank();
    }
}