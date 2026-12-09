package br.com.anderson.chat.modules.identity.application.dto.device.response;

import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.shared.bases.dto.BaseDTO;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Getter
@SuperBuilder
public class DeviceDTO extends BaseDTO {

    private final UUID userId;

    private final DevicePlatformEnum platform;

    private final @Nullable String name;

    private final @Nullable PushProviderEnum pushProvider;

    private final boolean hasPush;

    private final @Nullable String appVersion;

    private final @Nullable OffsetDateTime lastSeenAt;

    private final @Nullable OffsetDateTime revokedAt;

    private final boolean current;

    public static DeviceDTO from(DeviceEntity device) {
        return from(device, null);
    }

    public static DeviceDTO from(DeviceEntity device, @Nullable UUID currentDeviceId) {
        Objects.requireNonNull(device, "device");
        return DeviceDTO.builder()
                .id(device.getId())
                .version(device.getVersion())
                .createdAt(device.getCreatedAt())
                .updatedAt(device.getUpdatedAt())
                .deletedAt(device.getDeletedAt())
                .userId(device.getUserId())
                .platform(device.getPlatform())
                .name(device.getName())
                .pushProvider(device.getPushProvider())
                .hasPush(device.getPushToken() != null)
                .appVersion(device.getAppVersion())
                .lastSeenAt(device.getLastSeenAt())
                .revokedAt(device.getRevokedAt())
                .current(device.getId().equals(currentDeviceId))
                .build();
    }
}