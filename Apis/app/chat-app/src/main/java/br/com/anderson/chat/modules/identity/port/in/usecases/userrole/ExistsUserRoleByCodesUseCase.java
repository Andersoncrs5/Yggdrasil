package br.com.anderson.chat.modules.identity.port.in.usecases.userrole;

import br.com.anderson.chat.modules.identity.application.commands.userrole.ExistsUserRoleByCodesCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ExistsUserRoleByCodesUseCase extends UseCase<ExistsUserRoleByCodesCommand, Boolean> {
}