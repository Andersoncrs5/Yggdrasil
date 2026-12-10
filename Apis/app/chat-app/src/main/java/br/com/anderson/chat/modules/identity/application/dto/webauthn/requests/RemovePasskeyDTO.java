package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record RemovePasskeyDTO(@NotNull @PositiveOrZero Long version) {
}