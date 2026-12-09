package br.com.anderson.chat.modules.identity.port.in.usecases.roles;

import br.com.anderson.chat.modules.identity.application.commands.roles.FindAllRoleCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;
import br.com.anderson.chat.shared.page.Page;

public interface FindAllRoleUseCase extends UseCase<FindAllRoleCommand, Page<RoleEntity>> {
}