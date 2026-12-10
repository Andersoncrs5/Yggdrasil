package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.filter.WebauthnCredentialFilterDTO;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;

public record FindAllPasskeysCommand(@NonNull WebauthnCredentialFilterDTO filter) implements ICommand {

    public FindAllPasskeysCommand {
        Objects.requireNonNull(filter, "filter");
    }
}