package br.com.anderson.chat.modules.identity.application.dto.role.criteria;

import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.CODE_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.CODE_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.MAX_CODES_IN_FILTER;
import static br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules.NAME_MAX_LENGTH;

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
public class RoleCriteriaDTO {

    @Size(max = MAX_CODES_IN_FILTER)
    @Builder.Default
    private Set<@Pattern(regexp = CODE_REGEX, message = CODE_MESSAGE) String> codes = Set.of();

    @Size(min = 2, max = NAME_MAX_LENGTH)
    private @Nullable String name;

    @Builder.Default
    private StringMatchModeEnum nameMatch = StringMatchModeEnum.CONTAINS;

    private @Nullable Boolean active;

    private @Nullable Boolean system;

    public boolean isEmpty() {
        return codes.isEmpty()
                && !StringMatchRules.hasText(name)
                && active == null
                && system == null;
    }

    @AssertTrue(message = "CONTAINS requires at least 3 characters")
    public boolean isContainsTermLongEnough() {
        return StringMatchRules.longEnough(name, nameMatch);
    }
}