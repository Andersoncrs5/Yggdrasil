package br.com.anderson.chat.modules.identity.port.in.usecases.user;

import br.com.anderson.chat.modules.identity.application.commands.user.FindUserByWebauthnUserHandleCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindUserByWebauthnUserHandleUseCase extends UseCase<FindUserByWebauthnUserHandleCommand, UserEntity> {
}