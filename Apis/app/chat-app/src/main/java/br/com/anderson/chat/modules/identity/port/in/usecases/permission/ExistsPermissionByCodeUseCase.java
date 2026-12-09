package br.com.anderson.chat.modules.identity.port.in.usecases.permission;

import br.com.anderson.chat.modules.identity.application.commands.permission.ExistsPermissionByCodeCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ExistsPermissionByCodeUseCase extends UseCase<ExistsPermissionByCodeCommand, Boolean> {
}