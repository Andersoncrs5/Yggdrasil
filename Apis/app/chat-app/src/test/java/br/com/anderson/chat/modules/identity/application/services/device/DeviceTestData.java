package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

final class DeviceTestData {

    static final OffsetDateTime EARLIER = OffsetDateTime.of(2026, 12, 7, 13, 0, 0, 0, ZoneOffset.UTC);
    static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");
    static final UUID OTHER_USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000002");
    static final UUID DEVICE_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000f1");

    private DeviceTestData() {
    }

    static DeviceEntity device() {
        return device(DEVICE_ID, USER_ID);
    }

    static DeviceEntity device(UUID deviceId, UUID userId) {
        return DeviceEntity.register(deviceId, userId, DevicePlatformEnum.ANDROID, "Pixel", "1.0.0", EARLIER)
                .requireData();
    }

    static DeviceEntity deviceWithPush(String token) {
        DeviceEntity device = device();
        if (device.registerPushToken(PushProviderEnum.FCM, token, EARLIER).isFailure()) {
            throw new IllegalStateException("could not register push token in test data");
        }
        return device;
    }

    static DeviceEntity revokedDevice() {
        DeviceEntity device = device();
        device.revoke(EARLIER);
        return device;
    }
}