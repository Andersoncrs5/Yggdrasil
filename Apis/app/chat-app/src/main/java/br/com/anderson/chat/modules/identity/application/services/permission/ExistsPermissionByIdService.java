package br.com.anderson.chat.modules.identity.application.services.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.ExistsPermissionByIdCommand;
import br.com.anderson.chat.modules.identity.port.in.usecases.permission.ExistsPermissionByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ExistsPermissionByIdService implements ExistsPermissionByIdUseCase {

    private final PermissionRepository permissionRepository;

    @Override
    public @NonNull Result<Boolean> execute(ExistsPermissionByIdCommand command) {
        return Result.ok(permissionRepository.existsById(command.id()));
    }
}