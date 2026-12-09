package br.com.anderson.chat.modules.identity.application.commands.userrole;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record FindRolesOfUserCommand(
        @NonNull UUID userId
) implements ICommand {
}