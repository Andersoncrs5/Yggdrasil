package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.FindMyDeviceByIdCommand;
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
class FindMyDeviceByIdServiceTest {

    @Mock
    private DeviceRepository repository;

    private FindMyDeviceByIdService service;

    @BeforeEach
    void setUp() {
        service = new FindMyDeviceByIdService(repository);
    }

    @Test
    void returnsTheDeviceWhenItBelongsToTheUser() {
        DeviceEntity device = DeviceTestData.device();
        when(repository.findActiveByIdAndUserId(DEVICE_ID, USER_ID)).thenReturn(Optional.of(device));

        Result<DeviceEntity> result = service.execute(new FindMyDeviceByIdCommand(USER_ID, DEVICE_ID));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isSameAs(device);
        verify(repository, times(1)).findActiveByIdAndUserId(DEVICE_ID, USER_ID);
        verify(repository, never()).findById(any());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsNotFoundWhenTheDeviceIsMissingRevokedOrFromAnotherUser() {
        when(repository.findActiveByIdAndUserId(DEVICE_ID, USER_ID)).thenReturn(Optional.empty());

        Result<DeviceEntity> result = service.execute(new FindMyDeviceByIdCommand(USER_ID, DEVICE_ID));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).isEqualTo("Device not found");
    }

    @Test
    void exceptionPropagatesUnchanged() {
        QueryTimeoutException timeout = new QueryTimeoutException("timeout");
        when(repository.findActiveByIdAndUserId(DEVICE_ID, USER_ID)).thenThrow(timeout);

        assertThatThrownBy(() -> service.execute(new FindMyDeviceByIdCommand(USER_ID, DEVICE_ID))).isSameAs(timeout);
    }

    @Test
    void nullCommandIsRejectedAndIsNotTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(repository);
        assertThat(FindMyDeviceByIdService.class.getMethod("execute", FindMyDeviceByIdCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isFalse();
    }
}