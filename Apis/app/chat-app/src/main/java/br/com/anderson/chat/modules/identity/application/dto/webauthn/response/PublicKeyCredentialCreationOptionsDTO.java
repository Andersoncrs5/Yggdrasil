package br.com.anderson.chat.modules.identity.application.dto.webauthn.response;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

public record PublicKeyCredentialCreationOptionsDTO(
        RelyingParty rp,
        User user,
        String challenge,
        List<CredentialParameter> pubKeyCredParams,
        long timeout,
        List<CredentialDescriptor> excludeCredentials,
        AuthenticatorSelection authenticatorSelection,
        String attestation,
        Map<String, Object> extensions
) {

    public record RelyingParty(String id, String name) {
    }

    public record User(String id, String name, String displayName) {
    }

    public record CredentialParameter(String type, long alg) {
    }

    public record AuthenticatorSelection(
            String residentKey,
            boolean requireResidentKey,
            String userVerification,
            @Nullable String authenticatorAttachment
    ) {
    }
}