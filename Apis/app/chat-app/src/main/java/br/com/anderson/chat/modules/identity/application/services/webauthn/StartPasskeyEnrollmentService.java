package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.StartPasskeyEnrollmentCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyCeremonyDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO;
import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.StartPasskeyEnrollmentUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.modules.identity.port.out.webauthn.ChallengeGenerator;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyStore;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StartPasskeyEnrollmentService implements StartPasskeyEnrollmentUseCase {

    static final String INVALID_CODE = "Invalid or expired enrollment code";

    private final PasskeyEnrollmentCodes enrollmentCodes;
    private final UserRepository userRepository;
    private final WebauthnCredentialRepository credentialRepository;
    private final WebauthnCeremonyStore ceremonyStore;
    private final ChallengeGenerator challengeGenerator;
    private final PasskeyOptionsFactory optionsFactory;
    private final WebauthnProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> execute(@NonNull StartPasskeyEnrollmentCommand command) {
        Objects.requireNonNull(command, "command");
        OffsetDateTime now = OffsetDateTime.now(clock);

        Optional<UUID> userId = enrollmentCodes.redeem(command.code().strip());
        if (userId.isEmpty()) {
            return Result.unauthorized(INVALID_CODE);
        }

        Optional<UserEntity> found = userRepository.findByIdForUpdate(userId.get()).filter(UserEntity::canLogin);
        if (found.isEmpty()) {
            return Result.unauthorized(INVALID_CODE);
        }
        UserEntity user = found.get();

        List<WebauthnCredentialEntity> existing = credentialRepository.findAllActiveByUserId(user.getId());
        if (existing.size() >= properties.maxPasskeysPerUser()) {
            return Result.conflict("Passkey limit of " + properties.maxPasskeysPerUser() + " reached");
        }

        byte[] userHandle = user.getWebauthnUserHandle();
        if (userHandle == null) {
            userHandle = challengeGenerator.generate();
            Result<Void> assigned = user.assignWebauthnUserHandle(userHandle, now);
            if (assigned.isFailure()) {
                return Result.failure(assigned);
            }
            userRepository.update(user);
        }

        byte[] challenge = challengeGenerator.generate();
        UUID ceremonyId = UUID.randomUUID();
        ceremonyStore.save(WebauthnCeremony.enrollment(ceremonyId, challenge, user.getId()), properties.ceremonyTtl());

        PublicKeyCredentialCreationOptionsDTO options = optionsFactory.creation(
                challenge, userHandle, PasskeyCredentials.userName(user), user.getDisplayName(), existing);

        return Result.ok(new PasskeyCeremonyDTO<>(ceremonyId, options, now.plus(properties.ceremonyTtl())));
    }
}