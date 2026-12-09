package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.FindRolePermissionByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.rolepermission.FindRolePermissionByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindRolePermissionByIdService implements FindRolePermissionByIdUseCase {

    private final RolePermissionRepository rolePermissionRepository;

    @Override
    public @NonNull Result<RolePermissionEntity> execute(FindRolePermissionByIdCommand command) {
        return rolePermissionRepository.findById(command.id())
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Role permission not found"));
    }
}