package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.RegisterPushTokenCommand;
import br.com.anderson.chat.modules.identity.application.dto.device.request.RegisterPushTokenDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class RegisterPushTokenServiceTest {

    private static final String TOKEN = "fcm-token-abc";

    @Mock
    private DeviceRepository repository;

    private RegisterPushTokenService service;

    @BeforeEach
    void setUp() {
        service = new RegisterPushTokenService(repository,
                Clock.fixed(Instant.parse("2026-12-08T18:00:00Z"), ZoneOffset.UTC));
    }

    private static RegisterPushTokenCommand command(String token) {
        return new RegisterPushTokenCommand(USER_ID, DEVICE_ID, new RegisterPushTokenDTO(PushProviderEnum.FCM, token));
    }

    @Test
    void registersTheTokenClearsItFromOtherDevicesAndPersists() {
        DeviceEntity device = DeviceTestData.device();
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
        when(repository.update(device)).thenReturn(device);

        Result<DeviceEntity> result = service.execute(command(TOKEN));

        assertThat(result.isSuccess()).isTrue();
        assertThat(device.getPushProvider()).isEqualTo(PushProviderEnum.FCM);
        assertThat(device.getPushToken()).isEqualTo(TOKEN);

        InOrder order = inOrder(repository);
        order.verify(repository).findByIdForUpdate(DEVICE_ID);
        order.verify(repository).clearPushToken(TOKEN, DEVICE_ID);
        order.verify(repository).update(device);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void stripsTheTokenBeforeUsingIt() {
        DeviceEntity device = DeviceTestData.device();
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
        when(repository.update(device)).thenReturn(device);

        service.execute(command("  " + TOKEN + "  "));

        verify(repository).clearPushToken(TOKEN, DEVICE_ID);
        assertThat(device.getPushToken()).isEqualTo(TOKEN);
    }

    @Test
    void deviceOfAnotherUserReturnsNotFoundAndNothingIsCleared() {
        when(repository.findByIdForUpdate(DEVICE_ID))
                .thenReturn(Optional.of(DeviceTestData.device(DEVICE_ID, OTHER_USER_ID)));

        Result<DeviceEntity> result = service.execute(command(TOKEN));

        assertThat(result.getStatus()).isEqualTo(404);
        verify(repository, never()).clearPushToken(anyString(), any());
        verify(repository, never()).update(any());
    }

    @Test
    void revokedDeviceReturnsNotFound() {
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(DeviceTestData.revokedDevice()));

        assertThat(service.execute(command(TOKEN)).getStatus()).isEqualTo(404);
        verify(repository, never()).clearPushToken(anyString(), any());
    }

    @Test
    void invalidTokenRejectedByTheEntityNeverTouchesOtherDevices() {
        DeviceEntity device = DeviceTestData.device();
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));

        Result<DeviceEntity> result = service.execute(command("t".repeat(513)));

        assertThat(result.isFailure()).isTrue();
        verify(repository, never()).clearPushToken(anyString(), any());
        verify(repository, never()).update(any());
        verify(repository, times(1)).findByIdForUpdate(DEVICE_ID);
    }

    @Test
    void nullCommandIsRejectedAndIsTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(repository);
        assertThat(RegisterPushTokenService.class.getMethod("execute", RegisterPushTokenCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isTrue();
    }
}