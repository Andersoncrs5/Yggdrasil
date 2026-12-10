package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.Optional;

public record StartPasskeySignUpCommand(
        @NonNull Optional<String> phone,
        @NonNull Optional<String> email,
        @NonNull String displayName
) implements ICommand {

    public StartPasskeySignUpCommand {
        Objects.requireNonNull(phone, "phone");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(displayName, "displayName");
    }
}