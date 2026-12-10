package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.UUID;

public record FindMyPasskeyByIdCommand(
        @NonNull UUID userId,
        @NonNull UUID deviceId,
        @NonNull UUID passkeyId
) implements ICommand {

    public FindMyPasskeyByIdCommand {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(passkeyId, "passkeyId");
    }
}