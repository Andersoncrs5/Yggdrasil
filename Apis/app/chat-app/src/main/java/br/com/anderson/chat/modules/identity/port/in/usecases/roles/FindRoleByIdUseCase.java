package br.com.anderson.chat.modules.identity.port.in.usecases.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.FindRoleByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindRoleByIdUseCase extends UseCase<FindRoleByIdCommand, RoleEntity> {
}
