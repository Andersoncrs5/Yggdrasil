package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.RenamePasskeyCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.RenamePasskeyUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class RenamePasskeyService implements RenamePasskeyUseCase {

    private final WebauthnCredentialRepository credentialRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<PasskeyDTO> execute(@NonNull RenamePasskeyCommand command) {
        Objects.requireNonNull(command, "command");
        Optional<WebauthnCredentialEntity> found = credentialRepository.findByIdForUpdate(command.passkeyId())
                .filter(credential -> credential.belongsTo(command.userId()))
                .filter(WebauthnCredentialEntity::isActive);
        if (found.isEmpty()) {
            return Result.notFound("Passkey not found");
        }
        WebauthnCredentialEntity credential = found.get();

        if (credential.getVersion() != command.version()) {
            return Result.conflict("Passkey was modified by another request");
        }

        long versionBefore = credential.getVersion();
        String labelBefore = credential.getLabel();
        Result<Void> renamed = credential.rename(command.label().orElse(null), OffsetDateTime.now(clock));
        if (renamed.isFailure()) {
            return Result.failure(renamed);
        }

        if (Objects.equals(labelBefore, credential.getLabel()) && versionBefore == credential.getVersion()) {
            return Result.ok(PasskeyDTO.from(credential, command.deviceId()));
        }
        return Result.ok(PasskeyDTO.from(credentialRepository.update(credential), command.deviceId()));
    }
}