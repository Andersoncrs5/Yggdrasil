package br.com.anderson.chat.modules.identity.port.in.usecases.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindUserRoleByCodesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindUserRoleByCodesUseCase extends UseCase<FindUserRoleByCodesCommand, UserRoleEntity> {
}