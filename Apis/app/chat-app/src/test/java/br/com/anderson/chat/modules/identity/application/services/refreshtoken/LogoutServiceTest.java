package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.LogoutCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class LogoutServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID DEVICE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");

    @Mock
    private DeviceRepository deviceRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private Clock clock;
    private LogoutService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
        service = new LogoutService(deviceRepository, refreshTokenRepository, clock);
    }

    private static DeviceEntity device(UUID ownerId) {
        return DeviceEntity.register(DEVICE_ID, ownerId, DevicePlatformEnum.ANDROID, "Pixel", "1.0.0",
                NOW.minusDays(10)).requireData();
    }

    private static LogoutCommand command() {
        return new LogoutCommand(USER_ID, DEVICE_ID);
    }

    @Nested
    class ActiveDevice {

        private DeviceEntity device;

        @BeforeEach
        void stub() {
            device = device(USER_ID);
            assertThat(device.registerPushToken(PushProviderEnum.FCM, "push-token", NOW.minusDays(1)).isSuccess()).isTrue();
            when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
            when(refreshTokenRepository.revokeAllByDeviceId(DEVICE_ID, RefreshTokenRevokedReasonEnum.LOGOUT)).thenReturn(2);
        }

        @Test
        void revokesTheTokensAndTheDevice() {
            Result<Integer> result = service.execute(command());

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isEqualTo(2);
            assertThat(device.isRevoked()).isTrue();
            assertThat(device.getRevokedAt()).isEqualTo(NOW);
            assertThat(device.getPushToken()).isNull();
            assertThat(device.getPushProvider()).isNull();
        }

        @Test
        void locksTheDeviceRevokesTokensThenUpdatesTheDevice() {
            service.execute(command());

            InOrder order = inOrder(deviceRepository, refreshTokenRepository);
            order.verify(deviceRepository).findByIdForUpdate(DEVICE_ID);
            order.verify(refreshTokenRepository).revokeAllByDeviceId(DEVICE_ID, RefreshTokenRevokedReasonEnum.LOGOUT);
            order.verify(deviceRepository).update(same(device));
            verifyNoMoreInteractions(deviceRepository, refreshTokenRepository);
        }
    }

    @Nested
    class AlreadyRevokedDevice {

        @Test
        void isIdempotentAndDoesNotUpdateTheDeviceAgain() {
            DeviceEntity device = device(USER_ID);
            device.revoke(NOW.minusHours(1));
            when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
            when(refreshTokenRepository.revokeAllByDeviceId(DEVICE_ID, RefreshTokenRevokedReasonEnum.LOGOUT)).thenReturn(0);

            Result<Integer> result = service.execute(command());

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isZero();
            assertThat(device.getRevokedAt()).isEqualTo(NOW.minusHours(1));
            verify(deviceRepository, never()).update(any());
        }
    }

    @Nested
    class NotFound {

        @Test
        void whenTheDeviceDoesNotExist() {
            when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.empty());

            Result<Integer> result = service.execute(command());

            assertThat(result.getStatus()).isEqualTo(404);
            verifyNoInteractions(refreshTokenRepository);
            verify(deviceRepository, never()).update(any());
        }

        @Test
        void whenTheDeviceBelongsToAnotherUser() {
            DeviceEntity device = device(OTHER_USER_ID);
            when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));

            Result<Integer> result = service.execute(command());

            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(device.isRevoked()).isFalse();
            verifyNoInteractions(refreshTokenRepository);
            verify(deviceRepository, never()).update(any());
        }
    }

    @Test
    void executeIsTransactional() throws NoSuchMethodException {
        Method execute = LogoutService.class.getMethod("execute", LogoutCommand.class);

        assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
        assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
    }
}