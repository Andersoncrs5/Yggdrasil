package br.com.anderson.chat.modules.identity.application.dto.user.filter;

import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.DISPLAY_NAME_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.EMAIL_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.USERNAME_MAX_LENGTH;

import br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import br.com.anderson.chat.shared.bases.filter.rules.StringMatchRules;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class UserFilterDTO extends FilterBaseDTO {

    public static final int MAX_IDS = 100;
    public static final int MAX_ROLE_CODES = 10;

    @Size(max = MAX_IDS)
    @Builder.Default
    private Set<UUID> ids = Set.of();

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
    @Pattern(regexp = "^\\S*$", message = "cannot contain spaces")
    private @Nullable String email;

    @Builder.Default
    private StringMatchModeEnum emailMatch = StringMatchModeEnum.EXACT;

    @Size(max = DISPLAY_NAME_MAX_LENGTH)
    private @Nullable String displayName;

    @Builder.Default
    private StringMatchModeEnum displayNameMatch = StringMatchModeEnum.CONTAINS;

    @Builder.Default
    private Set<UserStatusEnum> statuses = Set.of();

    @Size(max = MAX_ROLE_CODES)
    @Builder.Default
    private Set<@Pattern(regexp = RoleValidationRules.CODE_REGEX, message = RoleValidationRules.CODE_MESSAGE) String> roleCodes = Set.of();

    private @Nullable Boolean hasUsername;

    private @Nullable Boolean hasEmail;

    private @Nullable Boolean hasPhone;

    private @Nullable Boolean hasAvatar;

    private @Nullable Boolean hasPasskey;

    private @Nullable Boolean hasLastSeen;

    private @Nullable OffsetDateTime lastSeenAtMin;

    private @Nullable OffsetDateTime lastSeenAtMax;

    @AssertTrue(message = "lastSeenAtMin must be before or equal to lastSeenAtMax")
    public boolean isLastSeenAtRangeValid() {
        return lastSeenAtMin == null || lastSeenAtMax == null || !lastSeenAtMin.isAfter(lastSeenAtMax);
    }

    @AssertTrue(message = "lastSeenAtMin/lastSeenAtMax cannot be combined with hasLastSeen=false")
    public boolean isLastSeenConsistent() {
        boolean hasRange = lastSeenAtMin != null || lastSeenAtMax != null;
        return !hasRange || !Boolean.FALSE.equals(hasLastSeen);
    }

    @AssertTrue(message = "a value cannot be searched together with has<Field>=false for the same field")
    public boolean isPresenceConsistent() {
        return StringMatchRules.presenceConsistent(username, hasUsername)
                && StringMatchRules.presenceConsistent(email, hasEmail)
                && StringMatchRules.presenceConsistent(phone, hasPhone);
    }

    @AssertTrue(message = StringMatchRules.TOO_SHORT_MESSAGE)
    public boolean isSearchTermsLongEnough() {
        return StringMatchRules.longEnough(username, usernameMatch)
                && StringMatchRules.longEnough(phone, phoneMatch)
                && StringMatchRules.longEnough(email, emailMatch)
                && StringMatchRules.longEnough(displayName, displayNameMatch);
    }
}