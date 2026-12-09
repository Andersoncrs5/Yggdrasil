package br.com.anderson.chat.modules.identity.application.commands.rolepermission;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record DeleteRolePermissionByCodesCommand(
        @NonNull String roleCode,
        @NonNull String permissionCode
) implements ICommand {
}