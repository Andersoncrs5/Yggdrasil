package br.com.anderson.chat.modules.identity.port.in.usecases.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.ExistsPermissionByIdCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ExistsPermissionByIdUseCase extends UseCase<ExistsPermissionByIdCommand, Boolean> {
}