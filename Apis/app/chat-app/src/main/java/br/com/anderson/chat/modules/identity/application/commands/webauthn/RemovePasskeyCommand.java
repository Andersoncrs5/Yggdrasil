package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.UUID;

public record RemovePasskeyCommand(
        @NonNull UUID userId,
        @NonNull UUID passkeyId,
        @NonNull Long version
) implements ICommand {

    public RemovePasskeyCommand {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(passkeyId, "passkeyId");
        Objects.requireNonNull(version, "version");
    }
}