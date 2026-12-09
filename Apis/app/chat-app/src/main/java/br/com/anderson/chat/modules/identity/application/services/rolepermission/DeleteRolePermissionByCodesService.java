package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.DeleteRolePermissionByCodesCommand;
import br.com.anderson.chat.modules.identity.port.in.usecases.rolepermission.DeleteRolePermissionByCodesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DeleteRolePermissionByCodesService implements DeleteRolePermissionByCodesUseCase {

    private final RolePermissionRepository rolePermissionRepository;

    @Override
    @ResultTransaction
    public @NonNull Result<Void> execute(DeleteRolePermissionByCodesCommand command) {
        Result<RolePermissionCodes> parsed = RolePermissionCodes.parse(command.roleCode(), command.permissionCode());
        if (parsed.isFailure()) {
            return Result.failure(parsed);
        }

        RolePermissionCodes codes = parsed.requireData();

        if (!rolePermissionRepository.revoke(codes.roleCode(), codes.permissionCode())) {
            return Result.notFound("Role permission not found");
        }

        return Result.ok();
    }
}