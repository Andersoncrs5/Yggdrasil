package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.RevokeAllPasskeysOfUserCommand;
import br.com.anderson.chat.modules.identity.port.in.webauthn.RevokeAllPasskeysOfUserUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class RevokeAllPasskeysOfUserService implements RevokeAllPasskeysOfUserUseCase {

    private final WebauthnCredentialRepository credentialRepository;

    @Override
    @ResultTransaction
    public @NonNull Result<Integer> execute(@NonNull RevokeAllPasskeysOfUserCommand command) {
        Objects.requireNonNull(command, "command");
        return Result.ok(credentialRepository.revokeAllByUserId(command.userId(), command.reason()));
    }
}