package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindMyPasskeysCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyDTO;
import br.com.anderson.chat.modules.identity.port.in.webauthn.FindMyPasskeysUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FindMyPasskeysService implements FindMyPasskeysUseCase {

    private final WebauthnCredentialRepository credentialRepository;

    @Override
    @ResultTransaction(readOnly = true)
    public @NonNull Result<List<PasskeyDTO>> execute(@NonNull FindMyPasskeysCommand command) {
        Objects.requireNonNull(command, "command");
        return Result.ok(credentialRepository.findAllActiveByUserId(command.userId()).stream()
                .map(credential -> PasskeyDTO.from(credential, command.deviceId()))
                .toList());
    }
}