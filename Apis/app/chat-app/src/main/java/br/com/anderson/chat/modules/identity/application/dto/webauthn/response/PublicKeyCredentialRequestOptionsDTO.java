package br.com.anderson.chat.modules.identity.application.dto.webauthn.response;

import java.util.List;

public record PublicKeyCredentialRequestOptionsDTO(
        String challenge,
        String rpId,
        long timeout,
        List<CredentialDescriptor> allowCredentials,
        String userVerification
) {
}