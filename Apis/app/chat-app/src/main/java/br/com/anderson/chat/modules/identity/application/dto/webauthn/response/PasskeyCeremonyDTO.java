package br.com.anderson.chat.modules.identity.application.dto.webauthn.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record PasskeyCeremonyDTO<O>(UUID ceremonyId, O options, OffsetDateTime expiresAt) {
}