package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.UUID;

public record FinishPasskeyLoginCommand(
        @NonNull UUID ceremonyId,
        @NonNull String credentialJson,
        @NonNull PasskeyDeviceData device
) implements ICommand {

    public FinishPasskeyLoginCommand {
        Objects.requireNonNull(ceremonyId, "ceremonyId");
        Objects.requireNonNull(credentialJson, "credentialJson");
        Objects.requireNonNull(device, "device");
    }

    @Override
    public String toString() {
        return "FinishPasskeyLoginCommand[ceremonyId=" + ceremonyId + "]";
    }
}