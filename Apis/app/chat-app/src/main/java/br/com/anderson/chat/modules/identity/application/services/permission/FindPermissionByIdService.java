package br.com.anderson.chat.modules.identity.application.services.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.FindPermissionByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.permission.FindPermissionByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindPermissionByIdService implements FindPermissionByIdUseCase {

    private final PermissionRepository permissionRepository;

    @Override
    public @NonNull Result<PermissionEntity> execute(FindPermissionByIdCommand command) {
        return permissionRepository.findById(command.id())
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Permission not found"));
    }
}