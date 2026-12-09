package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.FindRefreshTokenByIdCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.RefreshTokenDTO;
import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.FindRefreshTokenByIdUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
public class FindRefreshTokenByIdService implements FindRefreshTokenByIdUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction(readOnly = true)
    public @NonNull Result<RefreshTokenDTO> execute(FindRefreshTokenByIdCommand command) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return refreshTokenRepository.findById(command.id())
                .map(token -> Result.ok(RefreshTokenDTO.from(token, now, properties.reuseGracePeriod())))
                .orElseGet(() -> Result.notFound("Refresh token not found"));
    }
}