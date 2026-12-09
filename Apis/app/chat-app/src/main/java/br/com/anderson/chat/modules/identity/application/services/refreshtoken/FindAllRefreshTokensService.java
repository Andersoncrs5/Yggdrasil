package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.FindAllRefreshTokensCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.RefreshTokenDTO;
import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.FindAllRefreshTokensUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
public class FindAllRefreshTokensService implements FindAllRefreshTokensUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction(readOnly = true)
    public Result<Page<RefreshTokenDTO>> execute(FindAllRefreshTokensCommand command) {
        Result<Page<RefreshTokenEntity>> result = refreshTokenRepository.search(command.dto());
        if (result.isFailure()) {
            return Result.failure(result);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Result.ok(result.requireData().map(token -> RefreshTokenDTO.from(token, now, properties.reuseGracePeriod())));
    }
}