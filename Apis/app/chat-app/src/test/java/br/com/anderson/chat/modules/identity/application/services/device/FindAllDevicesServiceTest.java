package br.com.anderson.chat.modules.identity.application.services.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.FindAllDevicesCommand;
import br.com.anderson.chat.modules.identity.application.dto.device.filter.DeviceFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.page.Page;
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
class FindAllDevicesServiceTest {

    @Mock
    private DeviceRepository repository;

    private FindAllDevicesService service;

    @BeforeEach
    void setUp() {
        service = new FindAllDevicesService(repository);
    }

    @Test
    void returnsTheExactResultAndPassesTheSameFilter() {
        DeviceFilterDTO filter = DeviceFilterDTO.builder().build();
        Result<Page<DeviceEntity>> expected = Result.ok(Page.of(List.of(DeviceTestData.device()), 1, 0, 20));
        when(repository.search(same(filter))).thenReturn(expected);

        Result<Page<DeviceEntity>> result = service.execute(new FindAllDevicesCommand(filter));

        assertThat(result).isSameAs(expected);
        verify(repository).search(same(filter));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void propagatesAFailureResult() {
        DeviceFilterDTO filter = DeviceFilterDTO.builder().build();
        Result<Page<DeviceEntity>> failure = Result.badRequest("Invalid sort field: secret");
        when(repository.search(filter)).thenReturn(failure);

        assertThat(service.execute(new FindAllDevicesCommand(filter))).isSameAs(failure);
    }

    @Test
    void exceptionPropagatesUnchanged() {
        DeviceFilterDTO filter = DeviceFilterDTO.builder().build();
        QueryTimeoutException timeout = new QueryTimeoutException("timeout");
        when(repository.search(filter)).thenThrow(timeout);

        assertThatThrownBy(() -> service.execute(new FindAllDevicesCommand(filter))).isSameAs(timeout);
    }

    @Test
    void nullCommandIsRejectedAndIsNotTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(repository);
        assertThat(FindAllDevicesService.class.getMethod("execute", FindAllDevicesCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isFalse();
    }
}