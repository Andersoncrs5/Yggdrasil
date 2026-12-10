package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.CredentialDescriptor;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO.AuthenticatorSelection;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO.CredentialParameter;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO.RelyingParty;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO.User;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialRequestOptionsDTO;
import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class PasskeyOptionsFactory {

    static final List<Long> COSE_ALGORITHMS = List.of(-7L, -8L, -257L);
    static final String PUBLIC_KEY = CredentialDescriptor.PUBLIC_KEY;
    static final String RESIDENT_KEY = "preferred";
    static final String ATTESTATION = "none";
    static final String USER_VERIFICATION_REQUIRED = "required";
    static final String USER_VERIFICATION_PREFERRED = "preferred";

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final WebauthnProperties properties;

    public @NonNull PublicKeyCredentialCreationOptionsDTO creation(byte @NonNull [] challenge,
                                                                   byte @NonNull [] userHandle,
                                                                   @NonNull String userName,
                                                                   @NonNull String displayName,
                                                                   @NonNull List<WebauthnCredentialEntity> existing) {
        Objects.requireNonNull(challenge, "challenge");
        Objects.requireNonNull(userHandle, "userHandle");
        Objects.requireNonNull(userName, "userName");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(existing, "existing");
        return new PublicKeyCredentialCreationOptionsDTO(
                new RelyingParty(properties.rpId(), properties.rpName()),
                new User(encode(userHandle), userName, displayName),
                encode(challenge),
                COSE_ALGORITHMS.stream().map(alg -> new CredentialParameter(PUBLIC_KEY, alg)).toList(),
                properties.timeout().toMillis(),
                existing.stream().map(PasskeyOptionsFactory::descriptor).toList(),
                new AuthenticatorSelection(RESIDENT_KEY, false, userVerification(), null),
                ATTESTATION,
                Map.of("credProps", true));
    }

    public @NonNull PublicKeyCredentialRequestOptionsDTO request(byte @NonNull [] challenge,
                                                                 @NonNull List<WebauthnCredentialEntity> allowed) {
        Objects.requireNonNull(challenge, "challenge");
        Objects.requireNonNull(allowed, "allowed");
        return new PublicKeyCredentialRequestOptionsDTO(
                encode(challenge),
                properties.rpId(),
                properties.timeout().toMillis(),
                allowed.stream().map(PasskeyOptionsFactory::descriptor).toList(),
                userVerification());
    }

    private String userVerification() {
        return properties.userVerificationRequired() ? USER_VERIFICATION_REQUIRED : USER_VERIFICATION_PREFERRED;
    }

    private static CredentialDescriptor descriptor(WebauthnCredentialEntity credential) {
        return new CredentialDescriptor(
                PUBLIC_KEY,
                encode(credential.getCredentialId()),
                credential.getTransports().stream().map(AuthenticatorTransportEnum::webValue).sorted().toList());
    }

    private static String encode(byte[] value) {
        return ENCODER.encodeToString(value);
    }
}