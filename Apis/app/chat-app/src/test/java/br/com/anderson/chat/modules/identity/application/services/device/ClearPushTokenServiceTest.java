package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.ClearPushTokenCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class ClearPushTokenServiceTest {

    @Mock
    private DeviceRepository repository;

    private ClearPushTokenService service;

    @BeforeEach
    void setUp() {
        service = new ClearPushTokenService(repository,
                Clock.fixed(Instant.parse("2026-12-08T18:00:00Z"), ZoneOffset.UTC));
    }

    private static ClearPushTokenCommand command() {
        return new ClearPushTokenCommand(USER_ID, DEVICE_ID);
    }

    @Test
    void clearsTheTokenAndPersists() {
        DeviceEntity device = DeviceTestData.deviceWithPush("fcm-token-abc");
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
        when(repository.update(device)).thenReturn(device);

        Result<Void> result = service.execute(command());

        assertThat(result.isSuccess()).isTrue();
        assertThat(device.getPushToken()).isNull();
        assertThat(device.getPushProvider()).isNull();
        verify(repository, times(1)).update(same(device));
    }

    @Test
    void deviceWithoutTokenReturnsOkWithoutUpdating() {
        DeviceEntity device = DeviceTestData.device();
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));

        Result<Void> result = service.execute(command());

        assertThat(result.isSuccess()).isTrue();
        verify(repository, never()).update(any());
    }

    @Test
    void deviceOfAnotherUserReturnsNotFoundAndKeepsItsToken() {
        DeviceEntity foreign = DeviceTestData.device(DEVICE_ID, OTHER_USER_ID);
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(foreign));

        assertThat(service.execute(command()).getStatus()).isEqualTo(404);
        verify(repository, never()).update(any());
    }

    @Test
    void missingDeviceReturnsNotFound() {
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.empty());

        assertThat(service.execute(command()).getStatus()).isEqualTo(404);
    }

    @Test
    void nullCommandIsRejectedAndIsTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(repository);
        assertThat(ClearPushTokenService.class.getMethod("execute", ClearPushTokenCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isTrue();
    }
}