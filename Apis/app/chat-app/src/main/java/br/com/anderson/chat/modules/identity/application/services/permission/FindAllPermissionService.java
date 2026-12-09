package br.com.anderson.chat.modules.identity.application.services.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.FindAllPermissionCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.permission.FindAllPermissionUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FindAllPermissionService implements FindAllPermissionUseCase {

    private final PermissionRepository permissionRepository;

    @Override
    public @NonNull Result<Page<PermissionEntity>> execute(FindAllPermissionCommand command) {
        return permissionRepository.search(command.dto());
    }
}