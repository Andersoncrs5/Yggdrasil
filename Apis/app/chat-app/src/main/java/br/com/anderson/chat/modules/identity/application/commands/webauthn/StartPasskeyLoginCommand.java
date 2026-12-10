package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.Optional;

public record StartPasskeyLoginCommand(@NonNull Optional<String> identifier) implements ICommand {

    public StartPasskeyLoginCommand {
        Objects.requireNonNull(identifier, "identifier");
    }
}