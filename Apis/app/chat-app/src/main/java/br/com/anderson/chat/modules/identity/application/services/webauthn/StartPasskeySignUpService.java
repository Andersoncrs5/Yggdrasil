package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.StartPasskeySignUpCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyCeremonyDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialCreationOptionsDTO;
import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.StartPasskeySignUpUseCase;
import br.com.anderson.chat.modules.identity.port.out.webauthn.ChallengeGenerator;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremony.SignUpProfile;
import br.com.anderson.chat.modules.identity.port.out.webauthn.WebauthnCeremonyStore;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StartPasskeySignUpService implements StartPasskeySignUpUseCase {

    private final WebauthnCeremonyStore ceremonyStore;
    private final ChallengeGenerator challengeGenerator;
    private final PasskeyOptionsFactory optionsFactory;
    private final WebauthnProperties properties;
    private final Clock clock;

    @Override
    public @NonNull Result<PasskeyCeremonyDTO<PublicKeyCredentialCreationOptionsDTO>> execute(@NonNull StartPasskeySignUpCommand command) {
        Objects.requireNonNull(command, "command");
        OffsetDateTime now = OffsetDateTime.now(clock);
        UUID userId = UUID.randomUUID();

        Result<UserEntity> draft = UserEntity.register(
                userId, command.phone().orElse(null), command.email().orElse(null), command.displayName(), now);
        if (draft.isFailure()) {
            return Result.failure(draft);
        }
        UserEntity user = draft.requireData();

        byte[] userHandle = challengeGenerator.generate();
        byte[] challenge = challengeGenerator.generate();
        UUID ceremonyId = UUID.randomUUID();

        SignUpProfile profile = new SignUpProfile(user.getPhone(), user.getEmail(), user.getDisplayName(), userHandle);
        ceremonyStore.save(WebauthnCeremony.signUp(ceremonyId, challenge, userId, profile), properties.ceremonyTtl());

        PublicKeyCredentialCreationOptionsDTO options = optionsFactory.creation(
                challenge, userHandle, PasskeyCredentials.userName(user), user.getDisplayName(), List.of());

        return Result.ok(new PasskeyCeremonyDTO<>(ceremonyId, options, now.plus(properties.ceremonyTtl())));
    }
}