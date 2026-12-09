package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RefreshTokenFamilyRevoker {

    private final RefreshTokenRepository refreshTokenRepository;

    @ResultTransaction(propagation = Propagation.REQUIRES_NEW)
    public int revokeForReuse(UUID familyId) {
        return refreshTokenRepository.revokeFamily(familyId, RefreshTokenRevokedReasonEnum.REUSE_DETECTED);
    }
}