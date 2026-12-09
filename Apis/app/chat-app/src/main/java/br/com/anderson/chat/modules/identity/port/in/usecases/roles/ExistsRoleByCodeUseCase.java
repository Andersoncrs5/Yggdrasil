package br.com.anderson.chat.modules.identity.port.in.usecases.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.ExistsRoleByCodeCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ExistsRoleByCodeUseCase extends UseCase<ExistsRoleByCodeCommand, Boolean> {
}