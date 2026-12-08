package br.com.anderson.chat.modules.identity.application.commands.bootstrap;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.Optional;

public record EnsureSuperAdminCommand(
        @NonNull String email,
        @NonNull String displayName,
        @NonNull Optional<String> phoneNumber
) implements ICommand {

    public EnsureSuperAdminCommand {
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(phoneNumber, "phoneNumber");
    }
}