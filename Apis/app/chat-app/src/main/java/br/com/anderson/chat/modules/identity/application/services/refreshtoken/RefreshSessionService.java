package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.RefreshSessionCommand;
import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.response.AuthTokensDTO;
import br.com.anderson.chat.modules.identity.application.properties.RefreshTokenProperties;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.RefreshSessionUseCase;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer;
import br.com.anderson.chat.modules.identity.port.out.AccessTokenIssuer.IssuedAccessToken;
import br.com.anderson.chat.modules.identity.port.out.RefreshTokenGenerator;
import br.com.anderson.chat.modules.identity.port.out.TokenHasher;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshSessionService implements RefreshSessionUseCase {

    static final String INVALID_SESSION = "Invalid refresh token";

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final DeviceRepository deviceRepository;
    private final RefreshTokenFamilyRevoker familyRevoker;
    private final RefreshTokenGenerator generator;
    private final TokenHasher hasher;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<AuthTokensDTO> execute(RefreshSessionCommand command) {
        OffsetDateTime now = OffsetDateTime.now(clock);

        Optional<RefreshTokenEntity> found = refreshTokenRepository.findByTokenHash(hasher.hash(command.refreshToken()));
        if (found.isEmpty()) {
            return Result.unauthorized(INVALID_SESSION);
        }
        RefreshTokenEntity current = found.get();

        switch (current.stateAt(now, properties.reuseGracePeriod())) {
            case VALID -> {
            }
            case REUSED -> {
                int revoked = familyRevoker.revokeForReuse(current.getFamilyId());
                log.warn("Refresh token reuse detected: familyId={}, userId={}, deviceId={}, revoked={}",
                        current.getFamilyId(), current.getUserId(), current.getDeviceId(), revoked);
                return Result.unauthorized(INVALID_SESSION);
            }
            case ROTATED_RECENTLY, EXPIRED, REVOKED -> {
                return Result.unauthorized(INVALID_SESSION);
            }
        }

        Optional<UserEntity> user = userRepository.findById(current.getUserId()).filter(UserEntity::canLogin);
        if (user.isEmpty()) {
            return Result.unauthorized(INVALID_SESSION);
        }

        Optional<DeviceEntity> lockedDevice = deviceRepository.findByIdForUpdate(current.getDeviceId())
                .filter(device -> device.belongsTo(current.getUserId()))
                .filter(DeviceEntity::isActive);
        if (lockedDevice.isEmpty()) {
            return Result.unauthorized(INVALID_SESSION);
        }
        DeviceEntity device = lockedDevice.get();

        String rawSuccessor = generator.generate();
        Result<RefreshTokenEntity> rotation = current.rotate(UUID.randomUUID(), hasher.hash(rawSuccessor), properties.ttl(), now);
        if (rotation.isFailure()) {
            return Result.failure(rotation);
        }
        RefreshTokenEntity successor = rotation.requireData();

        if (!refreshTokenRepository.rotate(current, successor)) {
            return Result.unauthorized(INVALID_SESSION);
        }

        Result<Void> seen = recordDeviceActivity(device, command.appVersion(), now);
        if (seen.isFailure()) {
            return Result.failure(seen);
        }

        IssuedAccessToken accessToken = accessTokenIssuer.issue(current.getUserId(), device.getId(), now);

        return Result.ok(AuthTokensDTO.bearer(
                accessToken.token(),
                accessToken.expiresAt(),
                rawSuccessor,
                successor.getExpiresAt()));
    }

    private Result<Void> recordDeviceActivity(DeviceEntity device, Optional<String> appVersion, OffsetDateTime now) {
        String previousVersion = device.getAppVersion();

        if (appVersion.isPresent()) {
            Result<Void> updated = device.updateAppVersion(appVersion.get(), now);
            if (updated.isFailure()) {
                return updated;
            }
        }
        device.recordSeen(now);

        if (Objects.equals(previousVersion, device.getAppVersion())) {
            deviceRepository.updateLastSeen(device.getId(), now);
        } else {
            deviceRepository.update(device);
        }
        return Result.ok();
    }
}