package br.com.anderson.chat.modules.identity.application.dto.rolepermission.filter;

import br.com.anderson.chat.modules.identity.application.dto.permission.criteria.PermissionCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules;
import br.com.anderson.chat.modules.identity.application.dto.role.criteria.RoleCriteriaDTO;
import br.com.anderson.chat.modules.identity.application.dto.role.rules.RoleValidationRules;
import br.com.anderson.chat.modules.identity.application.dto.rolepermission.filter.enums.RolePermissionIncludeEnum;
import br.com.anderson.chat.shared.bases.filter.FilterBaseDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Set;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class RolePermissionFilterDTO extends FilterBaseDTO {

    @Size(max = RoleValidationRules.CODE_MAX_LENGTH)
    @Pattern(regexp = RoleValidationRules.CODE_REGEX, message = RoleValidationRules.CODE_MESSAGE)
    private @Nullable String roleCode;

    @Size(max = PermissionValidationRules.CODE_MAX_LENGTH)
    @Pattern(regexp = PermissionValidationRules.CODE_REGEX, message = PermissionValidationRules.CODE_MESSAGE)
    private @Nullable String permissionCode;

    @Valid
    @NotNull
    @Builder.Default
    private RoleCriteriaDTO role = new RoleCriteriaDTO();

    @Valid
    @NotNull
    @Builder.Default
    private PermissionCriteriaDTO permission = new PermissionCriteriaDTO();

    @Builder.Default
    private Set<RolePermissionIncludeEnum> include = Set.of();

    public boolean includes(RolePermissionIncludeEnum relation) {
        return include.contains(relation);
    }
}