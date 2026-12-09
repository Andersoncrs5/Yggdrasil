package br.com.anderson.chat.modules.identity.port.in.usecases.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindAllUserRoleCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;
import br.com.anderson.chat.shared.page.Page;

public interface FindAllUserRoleUseCase extends UseCase<FindAllUserRoleCommand, Page<UserRoleEntity>> {
}