package br.com.anderson.chat.modules.identity.port.in.usecases.user;

import br.com.anderson.chat.modules.identity.application.commands.user.FindAllUserCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;
import br.com.anderson.chat.shared.page.Page;

public interface FindAllUserUseCase extends UseCase<FindAllUserCommand, Page<UserEntity>> {
}
