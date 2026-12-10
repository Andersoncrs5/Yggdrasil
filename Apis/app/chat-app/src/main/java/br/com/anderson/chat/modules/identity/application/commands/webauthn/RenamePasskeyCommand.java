package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record RenamePasskeyCommand(
        @NonNull UUID userId,
        @NonNull UUID deviceId,
        @NonNull UUID passkeyId,
        @NonNull Long version,
        @NonNull Optional<String> label
) implements ICommand {

    public RenamePasskeyCommand {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(passkeyId, "passkeyId");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(label, "label");
    }
}