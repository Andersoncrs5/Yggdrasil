package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.UUID;

public record RevokeAllPasskeysOfUserCommand(
        @NonNull UUID userId,
        @NonNull WebauthnRevokedReasonEnum reason
) implements ICommand {

    public RevokeAllPasskeysOfUserCommand {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(reason, "reason");
    }
}