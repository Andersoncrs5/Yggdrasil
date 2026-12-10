package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity.NewCredential;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.VerifiedRegistration;
import br.com.anderson.chat.shared.result.Result;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

final class PasskeyCredentials {

    static final String INVALID_CEREMONY = "is invalid or expired";
    static final String INVALID_CREDENTIAL = "could not be verified";
    static final String INVALID_LOGIN = "Invalid passkey";

    private PasskeyCredentials() {
    }

    static NewCredential toNewCredential(VerifiedRegistration verified,
                                         Optional<AuthenticatorAttachmentEnum> attachment,
                                         Optional<Boolean> discoverable,
                                         @Nullable UUID registeredDeviceId) {
        return new NewCredential(
                verified.credentialId(),
                verified.publicKeyCose(),
                verified.signCount(),
                verified.aaguid(),
                verified.attestationFormat(),
                verified.attestationObject(),
                verified.clientDataJson(),
                verified.transports(),
                attachment.orElse(null),
                discoverable.orElse(null),
                registeredDeviceId,
                verified.userVerified(),
                verified.backupEligible(),
                verified.backupState());
    }

    /**
     * Name shown by the authenticator for the account: email, then phone, then username, then the user id.
     */
    static String userName(UserEntity user) {
        if (user.getEmail() != null) {
            return user.getEmail();
        }
        if (user.getPhone() != null) {
            return user.getPhone();
        }
        return user.getUsername() != null ? user.getUsername() : user.getId().toString();
    }

    static <T> Result<T> invalidCeremony() {
        return Result.validation(Map.of("ceremonyId", List.of(INVALID_CEREMONY)));
    }

    static <T> Result<T> invalidCredential() {
        return Result.validation(Map.of("credential", List.of(INVALID_CREDENTIAL)));
    }

    static <T> Result<T> invalidLogin() {
        return Result.unauthorized(INVALID_LOGIN);
    }
}