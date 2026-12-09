package br.com.anderson.chat.modules.identity.port.in.usecases.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.FindAllPermissionCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;
import br.com.anderson.chat.shared.page.Page;

public interface FindAllPermissionUseCase extends UseCase<FindAllPermissionCommand, Page<PermissionEntity>> {
}