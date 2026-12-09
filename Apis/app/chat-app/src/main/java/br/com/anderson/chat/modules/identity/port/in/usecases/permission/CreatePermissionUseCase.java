package br.com.anderson.chat.modules.identity.port.in.usecases.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.CreatePermissionCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface CreatePermissionUseCase extends UseCase<CreatePermissionCommand, PermissionEntity> {
}