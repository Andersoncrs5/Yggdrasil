package br.com.anderson.chat.modules.identity.port.in.usecases.rolepermission;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.ExistsRolePermissionByCodesCommand;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface ExistsRolePermissionByCodesUseCase
        extends UseCase<ExistsRolePermissionByCodesCommand, Boolean> {
}