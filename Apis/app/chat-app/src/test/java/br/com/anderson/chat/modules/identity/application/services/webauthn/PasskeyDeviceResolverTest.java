package br.com.anderson.chat.modules.identity.application.services.webauthn;

import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.EARLIER;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.NOW;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.webauthn.WebauthnTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.PasskeyDeviceData;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class PasskeyDeviceResolverTest {

    private static final String TOO_LONG = "x".repeat(DeviceEntity.APP_VERSION_MAX_LENGTH + 1);

    @Mock
    private DeviceRepository repository;
    @Captor
    private ArgumentCaptor<DeviceEntity> deviceCaptor;

    private PasskeyDeviceResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new PasskeyDeviceResolver(repository);
    }

    private void stubInsertEchoes() {
        when(repository.insert(any(DeviceEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class NewDevice {

        @Test
        void registersAndInsertsADeviceWhenNoneIsGiven() {
            stubInsertEchoes();

            Result<DeviceEntity> result = resolver.resolve(USER_ID, WebauthnTestData.newDeviceData(), NOW);

            verify(repository).insert(deviceCaptor.capture());
            DeviceEntity inserted = deviceCaptor.getValue();
            assertThat(result.requireData()).isSameAs(inserted);
            assertThat(inserted.getUserId()).isEqualTo(USER_ID);
            assertThat(inserted.getPlatform()).isEqualTo(DevicePlatformEnum.ANDROID);
            assertThat(inserted.getName()).isEqualTo("Pixel 9");
            assertThat(inserted.getAppVersion()).isEqualTo("2.0.0");
            assertThat(inserted.getCreatedAt()).isEqualTo(NOW);
            assertThat(inserted.getId()).isNotEqualTo(DEVICE_ID);
            verify(repository, never()).findByIdForUpdate(any());
        }

        @Test
        void registersANewDeviceWhenTheGivenOneDoesNotExist() {
            when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.empty());
            stubInsertEchoes();

            Result<DeviceEntity> result = resolver.resolve(USER_ID, WebauthnTestData.deviceData(DEVICE_ID, "2.0.0"), NOW);

            assertThat(result.isSuccess()).isTrue();
            verify(repository).insert(any(DeviceEntity.class));
        }

        @Test
        void neverReusesTheDeviceOfAnotherUser() {
            DeviceEntity foreign = WebauthnTestData.device(DEVICE_ID, OTHER_USER_ID);
            when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(foreign));
            stubInsertEchoes();

            Result<DeviceEntity> result = resolver.resolve(USER_ID, WebauthnTestData.deviceData(DEVICE_ID, "2.0.0"), NOW);

            assertThat(result.requireData()).isNotSameAs(foreign);
            assertThat(result.requireData().getUserId()).isEqualTo(USER_ID);
            assertThat(foreign.getAppVersion()).isEqualTo("1.0.0");
            assertThat(foreign.getLastSeenAt()).isEqualTo(EARLIER);
            verify(repository, never()).update(any());
            verify(repository, never()).updateLastSeen(any(), any());
        }

        @Test
        void neverReusesARevokedDevice() {
            DeviceEntity revoked = WebauthnTestData.device();
            revoked.revoke(EARLIER);
            when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(revoked));
            stubInsertEchoes();

            Result<DeviceEntity> result = resolver.resolve(USER_ID, WebauthnTestData.deviceData(DEVICE_ID, "2.0.0"), NOW);

            assertThat(result.requireData()).isNotSameAs(revoked);
            verify(repository).insert(any(DeviceEntity.class));
        }

        @Test
        void invalidDeviceDataIsReturnedAndNothingIsInserted() {
            PasskeyDeviceData invalid = new PasskeyDeviceData(
                    Optional.empty(), DevicePlatformEnum.WEB, Optional.of("n".repeat(65)), Optional.empty());

            Result<DeviceEntity> result = resolver.resolve(USER_ID, invalid, NOW);

            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getValidationErrors()).containsKey("name");
            verify(repository, never()).insert(any());
        }
    }

    @Nested
    class ExistingDevice {

        private DeviceEntity device;

        @BeforeEach
        void stub() {
            device = WebauthnTestData.device();
            when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
        }

        @Test
        void sameAppVersionOnlyRecordsTheLastSeen() {
            Result<DeviceEntity> result = resolver.resolve(USER_ID, WebauthnTestData.deviceData(DEVICE_ID, "1.0.0"), NOW);

            assertThat(result.requireData()).isSameAs(device);
            assertThat(device.getLastSeenAt()).isEqualTo(NOW);
            InOrder order = inOrder(repository);
            order.verify(repository).findByIdForUpdate(DEVICE_ID);
            order.verify(repository).updateLastSeen(DEVICE_ID, NOW);
            verifyNoMoreInteractions(repository);
        }

        @Test
        void absentAppVersionKeepsTheCurrentOne() {
            Result<DeviceEntity> result = resolver.resolve(USER_ID, WebauthnTestData.deviceData(DEVICE_ID, null), NOW);

            assertThat(result.requireData().getAppVersion()).isEqualTo("1.0.0");
            verify(repository).updateLastSeen(DEVICE_ID, NOW);
            verify(repository, never()).update(any());
        }

        @Test
        void newAppVersionUpdatesTheWholeDevice() {
            when(repository.update(device)).thenReturn(device);

            Result<DeviceEntity> result = resolver.resolve(USER_ID, WebauthnTestData.deviceData(DEVICE_ID, "2.0.0"), NOW);

            assertThat(result.requireData()).isSameAs(device);
            assertThat(device.getAppVersion()).isEqualTo("2.0.0");
            assertThat(device.getLastSeenAt()).isEqualTo(NOW);
            assertThat(device.getUpdatedAt()).isEqualTo(NOW);
            verify(repository).update(same(device));
            verify(repository, never()).updateLastSeen(any(), any());
            verify(repository, never()).insert(any());
        }

        @Test
        void invalidAppVersionFailsWithoutPersisting() {
            Result<DeviceEntity> result = resolver.resolve(USER_ID, WebauthnTestData.deviceData(DEVICE_ID, TOO_LONG), NOW);

            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getValidationErrors()).containsKey("appVersion");
            assertThat(device.getAppVersion()).isEqualTo("1.0.0");
            verify(repository, never()).update(any());
            verify(repository, never()).updateLastSeen(any(), any());
            verify(repository, never()).insert(any());
        }
    }

    @Test
    void rejectsNullArguments() {
        PasskeyDeviceData data = WebauthnTestData.newDeviceData();

        assertThatThrownBy(() -> resolver.resolve(null, data, NOW)).hasMessage("userId");
        assertThatThrownBy(() -> resolver.resolve(USER_ID, null, NOW)).hasMessage("data");
        assertThatThrownBy(() -> resolver.resolve(USER_ID, data, null)).hasMessage("now");
        verifyNoInteractions(repository);
    }
}
