package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeyRegistrationCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.FinishPasskeyRegistrationUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyStore;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyTypeEnum;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerificationException;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnVerifier.VerifiedRegistration;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FinishPasskeyRegistrationService implements FinishPasskeyRegistrationUseCase {

    static final String USER_CANNOT_REGISTER = "User cannot register passkeys";

    private final WebauthnCeremonyStore ceremonyStore;
    private final WebauthnVerifier verifier;
    private final UserRepository userRepository;
    private final WebauthnCredentialRepository credentialRepository;
    private final WebauthnProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<PasskeyDTO> execute(@NonNull FinishPasskeyRegistrationCommand command) {
        Objects.requireNonNull(command, "command");
        OffsetDateTime now = OffsetDateTime.now(clock);

        Optional<WebauthnCeremony> found = ceremonyStore.consume(command.ceremonyId())
                .filter(ceremony -> ceremony.is(WebauthnCeremonyTypeEnum.REGISTRATION))
                .filter(ceremony -> command.userId().equals(ceremony.userId()))
                .filter(ceremony -> command.deviceId().equals(ceremony.deviceId()));
        if (found.isEmpty()) {
            return PasskeyCredentials.invalidCeremony();
        }

        Optional<UserEntity> user = userRepository.findByIdForUpdate(command.userId()).filter(UserEntity::canLogin);
        if (user.isEmpty()) {
            return Result.unauthorized(USER_CANNOT_REGISTER);
        }

        if (credentialRepository.countActiveByUserId(command.userId()) >= properties.maxPasskeysPerUser()) {
            return Result.conflict("Passkey limit of " + properties.maxPasskeysPerUser() + " reached");
        }

        VerifiedRegistration verified;
        try {
            verified = verifier.verifyRegistration(command.credentialJson(), found.get().challenge());
        } catch (WebauthnVerificationException ex) {
            return PasskeyCredentials.invalidCredential();
        }

        Result<WebauthnCredentialEntity> credential;
        try {
            credential = WebauthnCredentialEntity.register(
                    UUID.randomUUID(),
                    command.userId(),
                    PasskeyCredentials.toNewCredential(verified, command.authenticatorAttachment(),
                            command.discoverable(), command.deviceId()),
                    command.label().orElse(null),
                    now);
        } catch (IllegalArgumentException ex) {
            return PasskeyCredentials.invalidCredential();
        }
        if (credential.isFailure()) {
            return Result.failure(credential);
        }

        WebauthnCredentialEntity saved = credentialRepository.insert(credential.requireData());
        return Result.created(PasskeyDTO.from(saved, command.deviceId()));
    }
}