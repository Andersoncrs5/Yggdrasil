package br.com.anderson.chat.modules.identity.application.commands.roles;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record FindRoleByCodeCommand(
        @NonNull String code
) implements ICommand {
}