package br.com.anderson.chat.modules.identity.port.in.usecases.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindUserRoleByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindUserRoleByIdUseCase extends UseCase<FindUserRoleByIdCommand, UserRoleEntity> {
}