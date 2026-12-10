package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.UUID;

public record FindPasskeyByIdCommand(@NonNull UUID passkeyId) implements ICommand {

    public FindPasskeyByIdCommand {
        Objects.requireNonNull(passkeyId, "passkeyId");
    }
}