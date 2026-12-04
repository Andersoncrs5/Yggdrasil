package br.com.anderson.chat.modules.identity.application.commands.user;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

public record FindUserByEmailCommand(
        @NonNull String email
) implements ICommand {
}