package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.FindMyDevicesCommand;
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

import java.util.List;

@ExtendWith(MockitoExtension.class)
class FindMyDevicesServiceTest {

    @Mock
    private DeviceRepository repository;

    private FindMyDevicesService service;

    @BeforeEach
    void setUp() {
        service = new FindMyDevicesService(repository);
    }

    @Test
    void returnsTheActiveDevicesOfTheUser() {
        List<DeviceEntity> devices = List.of(DeviceTestData.device());
        when(repository.findAllActiveByUserId(USER_ID)).thenReturn(devices);

        Result<List<DeviceEntity>> result = service.execute(new FindMyDevicesCommand(USER_ID));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.requireData()).isEqualTo(devices);
        verify(repository, times(1)).findAllActiveByUserId(USER_ID);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsAnEmptyListWhenTheUserHasNoDevices() {
        when(repository.findAllActiveByUserId(USER_ID)).thenReturn(List.of());

        assertThat(service.execute(new FindMyDevicesCommand(USER_ID)).requireData()).isEmpty();
    }

    @Test
    void exceptionPropagatesUnchanged() {
        QueryTimeoutException timeout = new QueryTimeoutException("timeout");
        when(repository.findAllActiveByUserId(USER_ID)).thenThrow(timeout);

        assertThatThrownBy(() -> service.execute(new FindMyDevicesCommand(USER_ID))).isSameAs(timeout);
    }

    @Test
    void nullCommandIsRejectedAndIsNotTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(repository);
        assertThat(FindMyDevicesService.class.getMethod("execute", FindMyDevicesCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isFalse();
    }
}