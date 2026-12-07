package br.com.anderson.chat.modules.identity.application.commands.roles;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record DeleteRoleByIdCommand(
        @NonNull UUID id,
        @NonNull Long version
) implements ICommand {
}
