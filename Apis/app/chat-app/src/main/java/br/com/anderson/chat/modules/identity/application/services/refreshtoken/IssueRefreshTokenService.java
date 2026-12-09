package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.IssueRefreshTokenCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.IssuedRefreshToken;
import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.IssueRefreshTokenUseCase;
import br.com.anderson.chat.modules.identity.port.out.RefreshTokenGenerator;
import br.com.anderson.chat.modules.identity.port.out.TokenHasher;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IssueRefreshTokenService implements IssueRefreshTokenUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenGenerator generator;
    private final TokenHasher hasher;
    private final RefreshTokenProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<IssuedRefreshToken> execute(IssueRefreshTokenCommand command) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        String rawToken = generator.generate();

        RefreshTokenEntity token = RefreshTokenEntity.issueNewFamily(
                UUID.randomUUID(),
                command.userId(),
                command.deviceId(),
                hasher.hash(rawToken),
                properties.ttl(),
                properties.familyLifetime(),
                now);

        RefreshTokenEntity saved = refreshTokenRepository.insert(token);

        return Result.created(new IssuedRefreshToken(saved.getId(), saved.getFamilyId(), rawToken, saved.getExpiresAt()));
    }
}