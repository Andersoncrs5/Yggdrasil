package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.configs.security.annotations.PermissionAllowed;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindPasskeyByIdCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyAdminDTO;
import br.com.anderson.chat.modules.identity.port.in.webauthn.FindPasskeyByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FindPasskeyByIdService implements FindPasskeyByIdUseCase {

    private final WebauthnCredentialRepository credentialRepository;

    @Override
    @PermissionAllowed("passkey:read:any")
    @ResultTransaction(readOnly = true)
    public @NonNull Result<PasskeyAdminDTO> execute(@NonNull FindPasskeyByIdCommand command) {
        Objects.requireNonNull(command, "command");
        return credentialRepository.findByIdWithDeleted(command.passkeyId())
                .map(credential -> Result.ok(PasskeyAdminDTO.from(credential)))
                .orElseGet(() -> Result.notFound("Passkey not found"));
    }
}