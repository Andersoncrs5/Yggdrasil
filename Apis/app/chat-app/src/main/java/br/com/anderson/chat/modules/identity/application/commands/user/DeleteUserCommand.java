package br.com.anderson.chat.modules.identity.application.commands.user;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record DeleteUserCommand(
       @NonNull UUID id,
       @NonNull Long version
) implements ICommand {
}
