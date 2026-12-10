package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StartPasskeyEnrollmentDTO(
        @NotBlank @Size(max = 128) String code
) {

    @Override
    public String toString() {
        return "StartPasskeyEnrollmentDTO[code=***]";
    }
}