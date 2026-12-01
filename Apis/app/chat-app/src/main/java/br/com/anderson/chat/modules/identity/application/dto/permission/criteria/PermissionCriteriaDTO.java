package br.com.anderson.chat.modules.identity.application.dto.permission.criteria;

import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.ACTION_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CODE_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CODE_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.MAX_CODES_IN_FILTER;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.NAME_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.RESOURCE_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.SEGMENT_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.SEGMENT_REGEX;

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
public class PermissionCriteriaDTO {

    @Size(max = MAX_CODES_IN_FILTER)
    @Builder.Default
    private Set<@Pattern(regexp = CODE_REGEX, message = CODE_MESSAGE) String> codes = Set.of();

    @Size(max = RESOURCE_MAX_LENGTH)
    @Pattern(regexp = SEGMENT_REGEX, message = SEGMENT_MESSAGE)
    private @Nullable String resource;

    @Builder.Default
    private StringMatchModeEnum resourceMatch = StringMatchModeEnum.EXACT;

    @Size(max = ACTION_MAX_LENGTH)
    @Pattern(regexp = SEGMENT_REGEX, message = SEGMENT_MESSAGE)
    private @Nullable String action;

    @Builder.Default
    private StringMatchModeEnum actionMatch = StringMatchModeEnum.EXACT;

    @Size(min = 2, max = NAME_MAX_LENGTH)
    private @Nullable String name;

    @Builder.Default
    private StringMatchModeEnum nameMatch = StringMatchModeEnum.CONTAINS;

    private @Nullable Boolean active;

    private @Nullable Boolean system;

    public boolean isEmpty() {
        return codes.isEmpty()
                && !StringMatchRules.hasText(resource)
                && !StringMatchRules.hasText(action)
                && !StringMatchRules.hasText(name)
                && active == null
                && system == null;
    }

    @AssertTrue(message = "CONTAINS requires at least 3 characters")
    public boolean isContainsTermLongEnough() {
        return StringMatchRules.longEnough(resource, resourceMatch)
                && StringMatchRules.longEnough(action, actionMatch)
                && StringMatchRules.longEnough(name, nameMatch);
    }
}