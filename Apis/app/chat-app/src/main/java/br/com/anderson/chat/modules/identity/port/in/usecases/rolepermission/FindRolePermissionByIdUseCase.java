package br.com.anderson.chat.modules.identity.port.in.usecases.rolepermission;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.FindRolePermissionByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindRolePermissionByIdUseCase
        extends UseCase<FindRolePermissionByIdCommand, RolePermissionEntity> {
}