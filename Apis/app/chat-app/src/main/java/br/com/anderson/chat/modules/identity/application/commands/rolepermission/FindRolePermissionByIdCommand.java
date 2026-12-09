package br.com.anderson.chat.modules.identity.application.commands.rolepermission;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record FindRolePermissionByIdCommand(
        @NonNull UUID id
) implements ICommand {
}