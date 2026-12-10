package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeyEnrollmentCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.FinishPasskeyEnrollmentUseCase;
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
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinishPasskeyEnrollmentService implements FinishPasskeyEnrollmentUseCase {

    private final WebauthnCeremonyStore ceremonyStore;
    private final WebauthnVerifier verifier;
    private final UserRepository userRepository;
    private final WebauthnCredentialRepository credentialRepository;
    private final PasskeyDeviceResolver deviceResolver;
    private final PasskeySessionIssuer sessionIssuer;
    private final WebauthnProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<AuthTokensDTO> execute(@NonNull FinishPasskeyEnrollmentCommand command) {
        Objects.requireNonNull(command, "command");
        OffsetDateTime now = OffsetDateTime.now(clock);

        Optional<WebauthnCeremony> ceremony = ceremonyStore.consume(command.ceremonyId())
                .filter(found -> found.is(WebauthnCeremonyTypeEnum.ENROLLMENT));
        if (ceremony.isEmpty()) {
            return PasskeyCredentials.invalidCeremony();
        }
        UUID userId = Objects.requireNonNull(ceremony.get().userId(), "userId");

        Optional<UserEntity> user = userRepository.findByIdForUpdate(userId).filter(UserEntity::canLogin);
        if (user.isEmpty()) {
            return PasskeyCredentials.invalidCeremony();
        }

        if (credentialRepository.countActiveByUserId(userId) >= properties.maxPasskeysPerUser()) {
            return Result.conflict("Passkey limit of " + properties.maxPasskeysPerUser() + " reached");
        }

        VerifiedRegistration verified;
        try {
            verified = verifier.verifyRegistration(command.credentialJson(), ceremony.get().challenge());
        } catch (WebauthnVerificationException ex) {
            return PasskeyCredentials.invalidCredential();
        }

        Result<DeviceEntity> device = deviceResolver.resolve(userId, command.device(), now);
        if (device.isFailure()) {
            return Result.failure(device);
        }
        UUID deviceId = device.requireData().getId();

        Result<WebauthnCredentialEntity> credential;
        try {
            credential = WebauthnCredentialEntity.register(
                    UUID.randomUUID(),
                    userId,
                    PasskeyCredentials.toNewCredential(verified, command.authenticatorAttachment(),
                            command.discoverable(), deviceId),
                    command.label().orElse(null),
                    now);
        } catch (IllegalArgumentException ex) {
            return PasskeyCredentials.invalidCredential();
        }
        if (credential.isFailure()) {
            return Result.failure(credential);
        }
        WebauthnCredentialEntity saved = credentialRepository.insert(credential.requireData());
        log.warn("Passkey {} enrolled for user {} with a one-time code", saved.getId(), userId);

        Result<AuthTokensDTO> session = sessionIssuer.issue(userId, deviceId, now);
        if (session.isFailure()) {
            return session;
        }
        return Result.created(session.requireData());
    }
}