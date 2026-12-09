package br.com.anderson.chat.modules.identity.port.in.usecases.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindRolesOfUserCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

import java.util.List;

public interface FindRolesOfUserUseCase extends UseCase<FindRolesOfUserCommand, List<UserRoleEntity>> {
}