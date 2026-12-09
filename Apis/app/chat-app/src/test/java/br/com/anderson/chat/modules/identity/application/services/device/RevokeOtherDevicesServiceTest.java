package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeOtherDevicesCommand;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class RevokeOtherDevicesServiceTest {

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RevokeOtherDevicesService service;

    @BeforeEach
    void setUp() {
        service = new RevokeOtherDevicesService(deviceRepository, refreshTokenRepository);
    }

    private static RevokeOtherDevicesCommand command() {
        return new RevokeOtherDevicesCommand(USER_ID, DEVICE_ID);
    }

    @Test
    void revokesEveryOtherDeviceAndTheirTokensKeepingTheCurrentOne() {
        when(deviceRepository.findActiveByIdAndUserId(DEVICE_ID, USER_ID)).thenReturn(Optional.of(DeviceTestData.device()));
        when(deviceRepository.revokeAllByUserId(USER_ID, DEVICE_ID)).thenReturn(3);

        Result<Integer> result = service.execute(command());

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isEqualTo(3);

        InOrder order = inOrder(deviceRepository, refreshTokenRepository);
        order.verify(deviceRepository).findActiveByIdAndUserId(DEVICE_ID, USER_ID);
        order.verify(deviceRepository).revokeAllByUserId(USER_ID, DEVICE_ID);
        order.verify(refreshTokenRepository)
                .revokeAllByUserIdExceptDevice(USER_ID, DEVICE_ID, RefreshTokenRevokedReasonEnum.DEVICE_REVOKED);
        verifyNoMoreInteractions(deviceRepository, refreshTokenRepository);
    }

    @Test
    void neverUsesTheRevokeAllWithoutException() {
        when(deviceRepository.findActiveByIdAndUserId(DEVICE_ID, USER_ID)).thenReturn(Optional.of(DeviceTestData.device()));

        service.execute(command());

        verify(refreshTokenRepository, never()).revokeAllByUserId(any(), any());
    }

    @Test
    void zeroOtherDevicesStillSucceeds() {
        when(deviceRepository.findActiveByIdAndUserId(DEVICE_ID, USER_ID)).thenReturn(Optional.of(DeviceTestData.device()));
        when(deviceRepository.revokeAllByUserId(USER_ID, DEVICE_ID)).thenReturn(0);

        assertThat(service.execute(command()).requireData()).isZero();
    }

    @Test
    void unknownCurrentDeviceReturnsNotFoundAndRevokesNothing() {
        when(deviceRepository.findActiveByIdAndUserId(DEVICE_ID, USER_ID)).thenReturn(Optional.empty());

        Result<Integer> result = service.execute(command());

        assertThat(result.getStatus()).isEqualTo(404);
        verify(deviceRepository, never()).revokeAllByUserId(any(), any());
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void nullCommandIsRejectedAndIsTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(deviceRepository, refreshTokenRepository);
        assertThat(RevokeOtherDevicesService.class.getMethod("execute", RevokeOtherDevicesCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isTrue();
    }
}