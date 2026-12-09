package br.com.anderson.chat.modules.identity.application.commands.device;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record ClearPushTokenCommand(
        @NonNull UUID userId,
        @NonNull UUID deviceId
) implements ICommand {
}