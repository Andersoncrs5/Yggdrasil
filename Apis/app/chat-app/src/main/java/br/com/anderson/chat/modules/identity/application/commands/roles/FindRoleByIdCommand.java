package br.com.anderson.chat.modules.identity.application.commands.roles;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record FindRoleByIdCommand(
        @NonNull UUID id
) implements ICommand {
}
