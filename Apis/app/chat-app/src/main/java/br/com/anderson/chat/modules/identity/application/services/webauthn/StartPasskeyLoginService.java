package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.StartPasskeyLoginCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyCeremonyDTO;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PublicKeyCredentialRequestOptionsDTO;
import br.com.anderson.chat.modules.identity.application.properties.WebauthnProperties;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.StartPasskeyLoginUseCase;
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
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StartPasskeyLoginService implements StartPasskeyLoginUseCase {

    private final UserRepository userRepository;
    private final WebauthnCredentialRepository credentialRepository;
    private final WebauthnCeremonyStore ceremonyStore;
    private final ChallengeGenerator challengeGenerator;
    private final PasskeyOptionsFactory optionsFactory;
    private final WebauthnProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction(readOnly = true)
    public @NonNull Result<PasskeyCeremonyDTO<PublicKeyCredentialRequestOptionsDTO>> execute(@NonNull StartPasskeyLoginCommand command) {
        Objects.requireNonNull(command, "command");
        OffsetDateTime now = OffsetDateTime.now(clock);

        List<WebauthnCredentialEntity> allowed = command.identifier()
                .map(String::strip)
                .filter(identifier -> !identifier.isEmpty())
                .flatMap(this::findUser)
                .filter(UserEntity::canLogin)
                .map(user -> credentialRepository.findAllActiveByUserId(user.getId()))
                .orElse(List.of());

        byte[] challenge = challengeGenerator.generate();
        UUID ceremonyId = UUID.randomUUID();
        ceremonyStore.save(WebauthnCeremony.authentication(ceremonyId, challenge), properties.ceremonyTtl());

        return Result.ok(new PasskeyCeremonyDTO<>(
                ceremonyId, optionsFactory.request(challenge, allowed), now.plus(properties.ceremonyTtl())));
    }

    private Optional<UserEntity> findUser(String identifier) {
        if (identifier.contains("@")) {
            return userRepository.findByEmail(identifier.toLowerCase(Locale.ROOT));
        }
        return userRepository.findByPhone(identifier);
    }
}