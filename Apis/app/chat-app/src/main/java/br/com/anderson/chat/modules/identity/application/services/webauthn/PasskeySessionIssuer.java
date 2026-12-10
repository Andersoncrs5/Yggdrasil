package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.IssueRefreshTokenCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.IssuedRefreshToken;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.IssueRefreshTokenUseCase;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer.IssuedAccessToken;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PasskeySessionIssuer {

    private final IssueRefreshTokenUseCase issueRefreshToken;
    private final AccessTokenIssuer accessTokenIssuer;

    public @NonNull Result<AuthTokensDTO> issue(@NonNull UUID userId, @NonNull UUID deviceId, @NonNull OffsetDateTime now) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(now, "now");

        Result<IssuedRefreshToken> refresh = issueRefreshToken.execute(new IssueRefreshTokenCommand(userId, deviceId));
        if (refresh.isFailure()) {
            return Result.failure(refresh);
        }
        IssuedRefreshToken refreshToken = refresh.requireData();
        IssuedAccessToken accessToken = accessTokenIssuer.issue(userId, deviceId, now);

        return Result.ok(AuthTokensDTO.bearer(
                accessToken.token(),
                accessToken.expiresAt(),
                refreshToken.rawToken(),
                refreshToken.expiresAt()));
    }
}