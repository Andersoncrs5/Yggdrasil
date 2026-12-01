package br.com.anderson.chat.modules.identity.application.dto.user.filter;

import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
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

import static br.com.anderson.chat.modules.identity.application.dto.user.rules.UserValidationRules.*;

/**
 * Filtro da listagem administrativa de usuários.
 * Ex.: ?phone=+5586&phoneMatch=STARTS_WITH&username=ander&usernameMatch=CONTAINS&statuses=BANNED
 *
 * <p>Contém dados pessoais (telefone, e-mail): endpoint restrito a admin/moderação.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class UserFilterDTO extends FilterBaseDTO {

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

    private @Nullable OffsetDateTime lastSeenAtMin;

    private @Nullable OffsetDateTime lastSeenAtMax;

    @AssertTrue(message = "lastSeenAtMin must be before or equal to lastSeenAtMax")
    public boolean isLastSeenAtRangeValid() {
        return lastSeenAtMin == null || lastSeenAtMax == null || !lastSeenAtMin.isAfter(lastSeenAtMax);
    }

    @AssertTrue(message = "CONTAINS requires at least 3 characters")
    public boolean isContainsTermLongEnough() {
        return longEnough(username, usernameMatch)
                && longEnough(phone, phoneMatch)
                && longEnough(email, emailMatch);
    }

    private static boolean longEnough(@Nullable String value, StringMatchModeEnum mode) {
        return value == null || mode != StringMatchModeEnum.CONTAINS || value.strip().length() >= 3;
    }
}