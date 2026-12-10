package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.configs.security.annotations.PermissionAllowed;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.FindAllPasskeysCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyAdminDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.port.in.webauthn.FindAllPasskeysUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FindAllPasskeysService implements FindAllPasskeysUseCase {

    private final WebauthnCredentialRepository credentialRepository;

    @Override
    @PermissionAllowed("passkey:read:any")
    @ResultTransaction(readOnly = true)
    public @NonNull Result<Page<PasskeyAdminDTO>> execute(@NonNull FindAllPasskeysCommand command) {
        Objects.requireNonNull(command, "command");
        Result<Page<WebauthnCredentialEntity>> result = credentialRepository.search(command.filter());
        if (result.isFailure()) {
            return Result.failure(result);
        }
        return Result.ok(result.requireData().map(PasskeyAdminDTO::from));
    }
}