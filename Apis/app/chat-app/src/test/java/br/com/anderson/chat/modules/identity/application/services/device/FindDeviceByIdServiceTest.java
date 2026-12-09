package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.DEVICE_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.FindDeviceByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class FindDeviceByIdServiceTest {

    @Mock
    private DeviceRepository repository;

    private FindDeviceByIdService service;

    @BeforeEach
    void setUp() {
        service = new FindDeviceByIdService(repository);
    }

    @Test
    void returnsTheDeviceFromTheRepository() {
        DeviceEntity device = DeviceTestData.device();
        when(repository.findById(DEVICE_ID)).thenReturn(Optional.of(device));

        Result<DeviceEntity> result = service.execute(new FindDeviceByIdCommand(DEVICE_ID));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isSameAs(device);
        verify(repository, times(1)).findById(DEVICE_ID);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void revokedDeviceIsStillVisibleToAdmins() {
        DeviceEntity revoked = DeviceTestData.revokedDevice();
        when(repository.findById(DEVICE_ID)).thenReturn(Optional.of(revoked));

        Result<DeviceEntity> result = service.execute(new FindDeviceByIdCommand(DEVICE_ID));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData().isActive()).isFalse();
    }

    @Test
    void returnsNotFoundWhenMissing() {
        when(repository.findById(DEVICE_ID)).thenReturn(Optional.empty());

        Result<DeviceEntity> result = service.execute(new FindDeviceByIdCommand(DEVICE_ID));

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).isEqualTo("Device not found");
    }

    @Test
    void exceptionPropagatesUnchanged() {
        QueryTimeoutException timeout = new QueryTimeoutException("timeout");
        when(repository.findById(DEVICE_ID)).thenThrow(timeout);

        assertThatThrownBy(() -> service.execute(new FindDeviceByIdCommand(DEVICE_ID))).isSameAs(timeout);
    }

    @Test
    void nullCommandIsRejectedAndIsNotTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(repository);
        assertThat(FindDeviceByIdService.class.getMethod("execute", FindDeviceByIdCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isFalse();
    }
}