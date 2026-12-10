package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

public record FinishPasskeyLoginDTO(
        @NotNull UUID ceremonyId,
        @NotNull JsonNode credential,
        @NotNull @Valid PasskeyDeviceDTO device
) {
}