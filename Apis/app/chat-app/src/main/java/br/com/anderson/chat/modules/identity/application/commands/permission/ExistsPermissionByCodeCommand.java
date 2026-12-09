package br.com.anderson.chat.modules.identity.application.commands.permission;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record ExistsPermissionByCodeCommand(
        @NonNull String code
) implements ICommand {
}