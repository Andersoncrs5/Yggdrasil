package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindMyPasskeyByIdCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.FindMyPasskeyByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FindMyPasskeyByIdService implements FindMyPasskeyByIdUseCase {

    private final WebauthnCredentialRepository credentialRepository;

    @Override
    @ResultTransaction(readOnly = true)
    public @NonNull Result<PasskeyDTO> execute(@NonNull FindMyPasskeyByIdCommand command) {
        Objects.requireNonNull(command, "command");
        return credentialRepository.findById(command.passkeyId())
                .filter(credential -> credential.belongsTo(command.userId()))
                .filter(WebauthnCredentialEntity::isActive)
                .map(credential -> Result.ok(PasskeyDTO.from(credential, command.deviceId())))
                .orElseGet(() -> Result.notFound("Passkey not found"));
    }
}