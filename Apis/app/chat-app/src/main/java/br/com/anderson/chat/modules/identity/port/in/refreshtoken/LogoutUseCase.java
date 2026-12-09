package br.com.anderson.chat.modules.identity.port.in.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.LogoutCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface LogoutUseCase extends UseCase<LogoutCommand, Integer> {
}