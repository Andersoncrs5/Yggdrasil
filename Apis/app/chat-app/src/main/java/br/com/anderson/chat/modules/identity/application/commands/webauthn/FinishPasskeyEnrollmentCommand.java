package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record FinishPasskeyEnrollmentCommand(
        @NonNull UUID ceremonyId,
        @NonNull String credentialJson,
        @NonNull Optional<AuthenticatorAttachmentEnum> authenticatorAttachment,
        @NonNull Optional<Boolean> discoverable,
        @NonNull Optional<String> label,
        @NonNull PasskeyDeviceData device
) implements ICommand {

    public FinishPasskeyEnrollmentCommand {
        Objects.requireNonNull(ceremonyId, "ceremonyId");
        Objects.requireNonNull(credentialJson, "credentialJson");
        Objects.requireNonNull(authenticatorAttachment, "authenticatorAttachment");
        Objects.requireNonNull(discoverable, "discoverable");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(device, "device");
    }

    @Override
    public String toString() {
        return "FinishPasskeyEnrollmentCommand[ceremonyId=" + ceremonyId + "]";
    }
}