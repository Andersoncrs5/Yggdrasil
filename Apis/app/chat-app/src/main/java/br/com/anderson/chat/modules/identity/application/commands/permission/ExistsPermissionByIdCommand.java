package br.com.anderson.chat.modules.identity.application.commands.permission;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record ExistsPermissionByIdCommand(
        @NonNull UUID id
) implements ICommand {
}