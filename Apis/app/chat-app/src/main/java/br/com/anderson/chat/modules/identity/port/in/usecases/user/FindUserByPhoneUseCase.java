package br.com.anderson.chat.modules.identity.port.in.usecases.user;

import br.com.anderson.chat.modules.identity.application.commands.user.FindUserByPhoneCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindUserByPhoneUseCase extends UseCase<FindUserByPhoneCommand, UserEntity> {
}