package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.RevokeRefreshTokenFamilyCommand;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.RevokeRefreshTokenFamilyUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RevokeRefreshTokenFamilyService implements RevokeRefreshTokenFamilyUseCase {

    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    @ResultTransaction
    public Result<Integer> execute(RevokeRefreshTokenFamilyCommand command) {
        int revoked = refreshTokenRepository.revokeFamily(command.familyId(), RefreshTokenRevokedReasonEnum.ADMIN);
        if (revoked > 0) {
            return Result.ok(revoked);
        }
        if (refreshTokenRepository.findById(command.familyId()).isEmpty()) {
            return Result.notFound("Refresh token family not found");
        }
        return Result.ok(0);
    }
}