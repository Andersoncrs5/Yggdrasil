package br.com.anderson.chat.modules.identity.port.in.usecases.user;

import br.com.anderson.chat.modules.identity.application.commands.user.ExistsUserByPhoneCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ExistsUserByPhoneUseCase extends UseCase<ExistsUserByPhoneCommand, Boolean> {
}