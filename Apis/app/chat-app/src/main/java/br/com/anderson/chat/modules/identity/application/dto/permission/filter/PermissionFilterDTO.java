package br.com.anderson.chat.modules.identity.application.dto.permission.filter;

import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.ACTION_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CODE_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CODE_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CODE_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.CONTAINS_MIN_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.DESCRIPTION_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.KEY_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.KEY_TERM_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.KEY_TERM_REGEX;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.MAX_CODES_IN_FILTER;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.NAME_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.RESOURCE_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.SEGMENT_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules.SEGMENT_REGEX;

import br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class PermissionFilterDTO extends FilterBaseDTO {

    @Size(max = CODE_MAX_LENGTH)
    @Pattern(regexp = SEGMENT_REGEX, message = SEGMENT_MESSAGE)
    private @Nullable String code;

    @Builder.Default
    private StringMatchModeEnum codeMatch = StringMatchModeEnum.EXACT;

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

    @Size(min = 2, max = DESCRIPTION_MAX_LENGTH)
    private @Nullable String description;

    @Builder.Default
    private StringMatchModeEnum descriptionMatch = StringMatchModeEnum.CONTAINS;

    @Size(max = KEY_MAX_LENGTH)
    @Pattern(regexp = KEY_TERM_REGEX, message = KEY_TERM_MESSAGE)
    private @Nullable String colorKey;

    @Size(max = RoleValidationRules.CODE_MAX_LENGTH)
    @Pattern(regexp = RoleValidationRules.CODE_REGEX, message = RoleValidationRules.CODE_MESSAGE)
    private @Nullable String roleCode;

    private @Nullable Boolean active;

    private @Nullable Boolean system;

    private @Nullable UUID createdBy;

    private @Nullable Boolean createdBySystem;

    @PositiveOrZero
    private @Nullable Integer displayOrderMin;

    @PositiveOrZero
    private @Nullable Integer displayOrderMax;

    @AssertTrue(message = "displayOrderMin must be less than or equal to displayOrderMax")
    public boolean isDisplayOrderRangeValid() {
        return displayOrderMin == null || displayOrderMax == null || displayOrderMin <= displayOrderMax;
    }

    @AssertTrue(message = "createdBy cannot be combined with createdBySystem=true")
    public boolean isCreatedByConsistent() {
        return createdBy == null || !Boolean.TRUE.equals(createdBySystem);
    }

    @AssertTrue(message = "CONTAINS requires at least 3 characters")
    public boolean isContainsTermLongEnough() {
        return longEnough(code, codeMatch)
                && longEnough(resource, resourceMatch)
                && longEnough(action, actionMatch)
                && longEnough(name, nameMatch)
                && longEnough(description, descriptionMatch);
    }

    private static boolean longEnough(@Nullable String value, StringMatchModeEnum mode) {
        return value == null || mode != StringMatchModeEnum.CONTAINS || value.strip().length() >= CONTAINS_MIN_LENGTH;
    }
}