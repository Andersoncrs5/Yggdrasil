package br.com.anderson.chat.modules.identity.application.dto.userrole.filter;

import br.com.anderson.chat.modules.identity.application.dto.role.criteria.RoleCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.user.criteria.UserCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.enums.UserRoleIncludeEnum;
import br.com.anderson.chat.modules.identity.application.dto.userrole.rules.UserRoleValidationRules;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
public class UserRoleFilterDTO extends FilterBaseDTO {

    private @Nullable UUID userId;

    @Pattern(regexp = UserRoleValidationRules.ROLE_CODE_REGEX, message = UserRoleValidationRules.ROLE_CODE_MESSAGE)
    private @Nullable String roleCode;

    private @Nullable UUID grantedBy;

    private @Nullable Boolean grantedBySystem;

    private @Nullable OffsetDateTime grantedAtMin;

    private @Nullable OffsetDateTime grantedAtMax;

    @Valid
    @NotNull
    @Builder.Default
    private UserCriteriaDTO user = new UserCriteriaDTO();

    @Valid
    @NotNull
    @Builder.Default
    private RoleCriteriaDTO role = new RoleCriteriaDTO();

    @Builder.Default
    private Set<UserRoleIncludeEnum> include = Set.of();

    public boolean includes(UserRoleIncludeEnum relation) {
        return include.contains(relation);
    }

    @AssertTrue(message = UserRoleValidationRules.GRANTED_AT_RANGE_MESSAGE)
    public boolean isGrantedAtRangeValid() {
        return grantedAtMin == null || grantedAtMax == null || !grantedAtMin.isAfter(grantedAtMax);
    }

    @AssertTrue(message = UserRoleValidationRules.GRANTED_BY_CONSISTENCY_MESSAGE)
    public boolean isGrantedByConsistent() {
        return grantedBy == null || !Boolean.TRUE.equals(grantedBySystem);
    }
}