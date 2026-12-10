package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.configs.security.annotations.PermissionAllowed;
import br.com.anderson.chat.modules.identity.application.commands.webauthn.RevokePasskeyCommand;
import br.com.anderson.chat.modules.identity.application.dto.webauthn.response.PasskeyAdminDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.in.webauthn.RevokePasskeyUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.WebauthnCredentialRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class RevokePasskeyService implements RevokePasskeyUseCase {

    private final WebauthnCredentialRepository credentialRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Override
    @PermissionAllowed("passkey:revoke")
    @ResultTransaction
    public @NonNull Result<PasskeyAdminDTO> execute(@NonNull RevokePasskeyCommand command) {
        Objects.requireNonNull(command, "command");
        Optional<WebauthnCredentialEntity> active = credentialRepository.findByIdForUpdate(command.passkeyId());
        if (active.isEmpty()) {
            return credentialRepository.findByIdWithDeleted(command.passkeyId())
                    .map(credential -> Result.ok(PasskeyAdminDTO.from(credential)))
                    .orElseGet(() -> Result.notFound("Passkey not found"));
        }
        WebauthnCredentialEntity credential = active.get();

        credential.remove(command.reason(), OffsetDateTime.now(clock));
        WebauthnCredentialEntity saved = credentialRepository.update(credential);

        if (command.reason().isSecurityIncident()) {
            int revoked = refreshTokenRepository.revokeAllByUserId(saved.getUserId(), RefreshTokenRevokedReasonEnum.ADMIN);
            log.warn("Passkey {} revoked as compromised; {} sessions of user {} revoked",
                    saved.getId(), revoked, saved.getUserId());
        }

        return Result.ok(PasskeyAdminDTO.from(saved));
    }
}