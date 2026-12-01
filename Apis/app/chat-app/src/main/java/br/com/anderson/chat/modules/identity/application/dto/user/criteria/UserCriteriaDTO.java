package br.com.anderson.chat.modules.identity.application.dto.user.criteria;

import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.DISPLAY_NAME_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.EMAIL_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.USERNAME_MAX_LENGTH;

import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.shared.bases.filter.rules.StringMatchRules;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

import java.util.Set;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserCriteriaDTO {

    @Size(max = USERNAME_MAX_LENGTH)
    @Pattern(regexp = "^[a-zA-Z0-9_]*$", message = "may contain only letters, digits or underscore")
    private @Nullable String username;

    @Builder.Default
    private StringMatchModeEnum usernameMatch = StringMatchModeEnum.EXACT;

    @Pattern(regexp = "^\\+?[0-9]{1,15}$", message = "may contain only an optional '+' followed by digits")
    private @Nullable String phone;

    @Builder.Default
    private StringMatchModeEnum phoneMatch = StringMatchModeEnum.EXACT;

    @Size(max = EMAIL_MAX_LENGTH)
    private @Nullable String email;

    @Builder.Default
    private StringMatchModeEnum emailMatch = StringMatchModeEnum.EXACT;

    @Size(min = 2, max = DISPLAY_NAME_MAX_LENGTH)
    private @Nullable String displayName;

    @Builder.Default
    private StringMatchModeEnum displayNameMatch = StringMatchModeEnum.CONTAINS;

    @Builder.Default
    private Set<UserStatusEnum> statuses = Set.of();

    public boolean isEmpty() {
        return !StringMatchRules.hasText(username)
                && !StringMatchRules.hasText(phone)
                && !StringMatchRules.hasText(email)
                && !StringMatchRules.hasText(displayName)
                && statuses.isEmpty();
    }

    @AssertTrue(message = "CONTAINS requires at least 3 characters")
    public boolean isContainsTermLongEnough() {
        return StringMatchRules.longEnough(username, usernameMatch)
                && StringMatchRules.longEnough(phone, phoneMatch)
                && StringMatchRules.longEnough(email, emailMatch)
                && StringMatchRules.longEnough(displayName, displayNameMatch);
    }
}