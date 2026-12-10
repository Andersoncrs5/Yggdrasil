package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.UUID;

public record RevokePasskeyCommand(
        @NonNull UUID passkeyId,
        @NonNull WebauthnRevokedReasonEnum reason
) implements ICommand {

    public RevokePasskeyCommand {
        Objects.requireNonNull(passkeyId, "passkeyId");
        Objects.requireNonNull(reason, "reason");
    }
}