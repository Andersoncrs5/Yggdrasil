package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.UUID;

public record StartPasskeyRegistrationCommand(@NonNull UUID userId, @NonNull UUID deviceId) implements ICommand {

    public StartPasskeyRegistrationCommand {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(deviceId, "deviceId");
    }
}