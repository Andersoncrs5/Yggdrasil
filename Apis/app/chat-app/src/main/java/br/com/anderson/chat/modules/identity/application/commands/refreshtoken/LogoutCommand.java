package br.com.anderson.chat.modules.identity.application.commands.refreshtoken;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record LogoutCommand(
        @NonNull UUID userId,
        @NonNull UUID deviceId
) implements ICommand {
}