package br.com.anderson.chat.modules.identity.port.in.usecases.user;

import br.com.anderson.chat.modules.identity.application.commands.user.ExistsUserByEmailCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ExistsUserByEmailUseCase extends UseCase<ExistsUserByEmailCommand, Boolean> {
}