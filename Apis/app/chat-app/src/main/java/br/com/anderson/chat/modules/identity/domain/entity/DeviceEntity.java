package br.com.anderson.chat.modules.identity.domain.entity;

import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.shared.bases.entity.BaseEntity;
import br.com.anderson.chat.shared.result.Result;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class DeviceEntity extends BaseEntity {

    public static final int NAME_MAX_LENGTH = 64;
    public static final int PUSH_TOKEN_MAX_LENGTH = 512;
    public static final int APP_VERSION_MAX_LENGTH = 32;

    private UUID userId;
    private DevicePlatformEnum platform;
    private @Nullable String name;
    private @Nullable PushProviderEnum pushProvider;
    private @Nullable String pushToken;
    private @Nullable String appVersion;
    private @Nullable OffsetDateTime lastSeenAt;
    private @Nullable OffsetDateTime revokedAt;

    public static Result<DeviceEntity> register(UUID id,
                                                UUID userId,
                                                DevicePlatformEnum platform,
                                                @Nullable String name,
                                                @Nullable String appVersion,
                                                OffsetDateTime now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(platform, "platform");
        Objects.requireNonNull(now, "now");

        String normalizedName = blankToNull(name);
        String normalizedVersion = blankToNull(appVersion);

        var errors = new LinkedHashMap<String, List<String>>();
        validateName(normalizedName, errors);
        validateAppVersion(normalizedVersion, errors);

        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        DeviceEntity device = DeviceEntity.builder()
                .id(id)
                .version(0)
                .createdAt(now)
                .updatedAt(now)
                .userId(userId)
                .platform(platform)
                .name(normalizedName)
                .appVersion(normalizedVersion)
                .lastSeenAt(now)
                .build();

        return Result.ok(device);
    }

    public Result<Void> registerPushToken(PushProviderEnum provider, String token, OffsetDateTime now) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(token, "token");

        Result<Void> active = requireActive();
        if (active.isFailure()) {
            return active;
        }

        String normalizedToken = token.strip();
        var errors = new LinkedHashMap<String, List<String>>();

        if (!platform.supports(provider)) {
            errors.put("pushProvider", List.of(provider + " is not supported on " + platform));
        }
        if (normalizedToken.isEmpty()) {
            errors.put("pushToken", List.of("is required"));
        } else if (normalizedToken.length() > PUSH_TOKEN_MAX_LENGTH) {
            errors.put("pushToken", List.of("exceeds the allowed size"));
        }
        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        if (provider == this.pushProvider && normalizedToken.equals(this.pushToken)) {
            return Result.ok();
        }

        this.pushProvider = provider;
        this.pushToken = normalizedToken;
        touch(now);
        return Result.ok();
    }

    public void clearPushToken(OffsetDateTime now) {
        if (this.pushProvider == null && this.pushToken == null) {
            return;
        }
        this.pushProvider = null;
        this.pushToken = null;
        touch(now);
    }

    public boolean canReceivePush() {
        return isActive() && pushProvider != null && pushToken != null;
    }

    public Result<Void> rename(@Nullable String newName, OffsetDateTime now) {
        Result<Void> active = requireActive();
        if (active.isFailure()) {
            return active;
        }

        String normalized = blankToNull(newName);
        var errors = new LinkedHashMap<String, List<String>>();
        validateName(normalized, errors);
        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        if (!Objects.equals(this.name, normalized)) {
            this.name = normalized;
            touch(now);
        }
        return Result.ok();
    }

    public Result<Void> updateAppVersion(@Nullable String newAppVersion, OffsetDateTime now) {
        Result<Void> active = requireActive();
        if (active.isFailure()) {
            return active;
        }

        String normalized = blankToNull(newAppVersion);
        var errors = new LinkedHashMap<String, List<String>>();
        validateAppVersion(normalized, errors);
        if (!errors.isEmpty()) {
            return Result.validation(errors);
        }

        if (!Objects.equals(this.appVersion, normalized)) {
            this.appVersion = normalized;
            touch(now);
        }
        return Result.ok();
    }

    public void recordSeen(OffsetDateTime now) {
        this.lastSeenAt = Objects.requireNonNull(now, "now");
    }

    public void revoke(OffsetDateTime now) {
        Objects.requireNonNull(now, "now");
        if (isRevoked()) {
            return;
        }
        this.revokedAt = now;
        this.pushProvider = null;
        this.pushToken = null;
        touch(now);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isActive() {
        return !isRevoked() && !isDeleted();
    }

    public boolean belongsTo(UUID otherUserId) {
        return userId.equals(otherUserId);
    }

    private Result<Void> requireActive() {
        return isActive()
                ? Result.ok()
                : Result.forbidden("Device is revoked");
    }

    private static void validateName(@Nullable String name, Map<String, List<String>> errors) {
        if (name != null && name.length() > NAME_MAX_LENGTH) {
            errors.put("name", List.of("exceeds the allowed size"));
        }
    }

    private static void validateAppVersion(@Nullable String appVersion, Map<String, List<String>> errors) {
        if (appVersion != null && appVersion.length() > APP_VERSION_MAX_LENGTH) {
            errors.put("appVersion", List.of("exceeds the allowed size"));
        }
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    @Override
    public String toString() {
        return "DeviceEntity[id=" + id + ", userId=" + userId + ", platform=" + platform
                + ", revoked=" + isRevoked() + ", version=" + version + "]";
    }
}