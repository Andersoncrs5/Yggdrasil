package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.PurgeExpiredRefreshTokensUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
public class PurgeExpiredRefreshTokensService implements PurgeExpiredRefreshTokensUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<Integer> execute() {
        OffsetDateTime cutoff = OffsetDateTime.now(clock).minus(properties.purgeRetention());
        int deleted = refreshTokenRepository.deleteExpiredBefore(cutoff, properties.purgeBatchSize());
        return Result.ok(deleted);
    }
}