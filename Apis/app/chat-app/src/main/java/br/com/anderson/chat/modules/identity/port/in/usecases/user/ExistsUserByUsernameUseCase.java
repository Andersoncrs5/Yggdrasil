package br.com.anderson.chat.modules.identity.port.in.usecases.user;

import br.com.anderson.chat.modules.identity.application.commands.user.ExistsUserByUsernameCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ExistsUserByUsernameUseCase extends UseCase<ExistsUserByUsernameCommand, Boolean> {
}