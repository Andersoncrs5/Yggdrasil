package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.FindRolePermissionByCodesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.rolepermission.FindRolePermissionByCodesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindRolePermissionByCodesService implements FindRolePermissionByCodesUseCase {

    private final RolePermissionRepository rolePermissionRepository;

    @Override
    public @NonNull Result<RolePermissionEntity> execute(FindRolePermissionByCodesCommand command) {
        Result<RolePermissionCodes> parsed = RolePermissionCodes.parse(command.roleCode(), command.permissionCode());
        if (parsed.isFailure()) {
            return Result.failure(parsed);
        }

        RolePermissionCodes codes = parsed.requireData();

        return rolePermissionRepository.findActive(codes.roleCode(), codes.permissionCode())
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Role permission not found"));
    }
}