package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.RemovePasskeyCommand;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.in.webauthn.RemovePasskeyUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RemovePasskeyService implements RemovePasskeyUseCase {

    static final int MINIMUM_PASSKEYS = 1;

    private final UserRepository userRepository;
    private final WebauthnCredentialRepository credentialRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<Void> execute(@NonNull RemovePasskeyCommand command) {
        Objects.requireNonNull(command, "command");
        if (userRepository.findByIdForUpdate(command.userId()).isEmpty()) {
            return Result.notFound("Passkey not found");
        }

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
        if (credentialRepository.countActiveByUserId(command.userId()) <= MINIMUM_PASSKEYS) {
            return Result.conflict("Cannot remove the last passkey of the account");
        }

        credential.remove(WebauthnRevokedReasonEnum.USER_REMOVED, OffsetDateTime.now(clock));
        credentialRepository.update(credential);
        return Result.ok();
    }
}