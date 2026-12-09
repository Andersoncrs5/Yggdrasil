package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.ExistsRolePermissionByCodesCommand;
import br.com.anderson.chat.modules.identity.port.in.usecases.rolepermission.ExistsRolePermissionByCodesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ExistsRolePermissionByCodesService implements ExistsRolePermissionByCodesUseCase {

    private final RolePermissionRepository rolePermissionRepository;

    @Override
    public @NonNull Result<Boolean> execute(ExistsRolePermissionByCodesCommand command) {
        Result<RolePermissionCodes> parsed = RolePermissionCodes.parse(command.roleCode(), command.permissionCode());
        if (parsed.isFailure()) {
            return Result.failure(parsed);
        }

        RolePermissionCodes codes = parsed.requireData();

        return Result.ok(rolePermissionRepository.existsActive(codes.roleCode(), codes.permissionCode()));
    }
}