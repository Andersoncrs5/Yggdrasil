package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FinishPasskeySignUpCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.FinishPasskeySignUpUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.modules.identity.port.out.webauthn.*;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony.SignUpProfile;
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
public class FinishPasskeySignUpService implements FinishPasskeySignUpUseCase {

    private final WebauthnCeremonyStore ceremonyStore;
    private final WebauthnVerifier verifier;
    private final UserRepository userRepository;
    private final DeviceRepository deviceRepository;
    private final WebauthnCredentialRepository credentialRepository;
    private final PasskeySessionIssuer sessionIssuer;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<AuthTokensDTO> execute(@NonNull FinishPasskeySignUpCommand command) {
        Objects.requireNonNull(command, "command");
        OffsetDateTime now = OffsetDateTime.now(clock);

        Optional<WebauthnCeremony> found = ceremonyStore.consume(command.ceremonyId())
                .filter(ceremony -> ceremony.is(WebauthnCeremonyTypeEnum.SIGN_UP));
        if (found.isEmpty()) {
            return PasskeyCredentials.invalidCeremony();
        }
        WebauthnCeremony ceremony = found.get();
        SignUpProfile profile = Objects.requireNonNull(ceremony.signUp(), "signUp");
        UUID userId = Objects.requireNonNull(ceremony.userId(), "userId");

        VerifiedRegistration verified;
        try {
            verified = verifier.verifyRegistration(command.credentialJson(), ceremony.challenge());
        } catch (WebauthnVerificationException ex) {
            return PasskeyCredentials.invalidCredential();
        }

        Result<UserEntity> registered = UserEntity.register(userId, profile.phone(), profile.email(), profile.displayName(), now);
        if (registered.isFailure()) {
            return Result.failure(registered);
        }
        UserEntity user = registered.requireData();
        Result<Void> handle = user.assignWebauthnUserHandle(profile.userHandle(), now);
        if (handle.isFailure()) {
            return Result.failure(handle);
        }
        userRepository.insert(user);

        Result<DeviceEntity> device = DeviceEntity.register(
                UUID.randomUUID(),
                userId,
                command.device().platform(),
                command.device().name().orElse(null),
                command.device().appVersion().orElse(null),
                now);
        if (device.isFailure()) {
            return Result.failure(device);
        }
        DeviceEntity savedDevice = deviceRepository.insert(device.requireData());

        Result<WebauthnCredentialEntity> credential;
        try {
            credential = WebauthnCredentialEntity.register(
                    UUID.randomUUID(),
                    userId,
                    PasskeyCredentials.toNewCredential(verified, command.authenticatorAttachment(),
                            command.discoverable(), savedDevice.getId()),
                    command.label().orElse(null),
                    now);
        } catch (IllegalArgumentException ex) {
            return PasskeyCredentials.invalidCredential();
        }
        if (credential.isFailure()) {
            return Result.failure(credential);
        }
        credentialRepository.insert(credential.requireData());

        Result<AuthTokensDTO> session = sessionIssuer.issue(userId, savedDevice.getId(), now);
        if (session.isFailure()) {
            return session;
        }
        return Result.created(session.requireData());
    }
}