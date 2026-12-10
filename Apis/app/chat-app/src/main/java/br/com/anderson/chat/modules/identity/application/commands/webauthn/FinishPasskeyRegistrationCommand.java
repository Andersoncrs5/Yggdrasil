package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.shared.contracts.commands.ICommand;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record FinishPasskeyRegistrationCommand(
        @NonNull UUID userId,
        @NonNull UUID deviceId,
        @NonNull UUID ceremonyId,
        @NonNull String credentialJson,
        @NonNull Optional<AuthenticatorAttachmentEnum> authenticatorAttachment,
        @NonNull Optional<Boolean> discoverable,
        @NonNull Optional<String> label
) implements ICommand {

    public FinishPasskeyRegistrationCommand {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(ceremonyId, "ceremonyId");
        Objects.requireNonNull(credentialJson, "credentialJson");
        Objects.requireNonNull(authenticatorAttachment, "authenticatorAttachment");
        Objects.requireNonNull(discoverable, "discoverable");
        Objects.requireNonNull(label, "label");
    }

    @Override
    public String toString() {
        return "FinishPasskeyRegistrationCommand[userId=" + userId + ", ceremonyId=" + ceremonyId + "]";
    }
}