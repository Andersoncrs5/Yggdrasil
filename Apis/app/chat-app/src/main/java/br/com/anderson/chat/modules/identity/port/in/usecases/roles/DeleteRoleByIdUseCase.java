package br.com.anderson.chat.modules.identity.port.in.usecases.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.DeleteRoleByIdCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface DeleteRoleByIdUseCase extends UseCase<DeleteRoleByIdCommand, Void> {
}
