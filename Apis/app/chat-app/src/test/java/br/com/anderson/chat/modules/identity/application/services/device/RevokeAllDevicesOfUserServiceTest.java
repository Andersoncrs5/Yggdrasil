package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeAllDevicesOfUserCommand;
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
import org.springframework.dao.QueryTimeoutException;

@ExtendWith(MockitoExtension.class)
class RevokeAllDevicesOfUserServiceTest {

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RevokeAllDevicesOfUserService service;

    @BeforeEach
    void setUp() {
        service = new RevokeAllDevicesOfUserService(deviceRepository, refreshTokenRepository);
    }

    @Test
    void revokesEveryDeviceAndEveryTokenWithTheAdminReason() {
        when(deviceRepository.revokeAllByUserId(eq(USER_ID), isNull())).thenReturn(4);

        Result<Integer> result = service.execute(new RevokeAllDevicesOfUserCommand(USER_ID));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.requireData()).isEqualTo(4);

        InOrder order = inOrder(deviceRepository, refreshTokenRepository);
        order.verify(deviceRepository).revokeAllByUserId(eq(USER_ID), isNull());
        order.verify(refreshTokenRepository).revokeAllByUserId(USER_ID, RefreshTokenRevokedReasonEnum.ADMIN);
        verifyNoMoreInteractions(deviceRepository, refreshTokenRepository);
    }

    @Test
    void userWithoutDevicesStillRevokesTokensAndReturnsZero() {
        when(deviceRepository.revokeAllByUserId(eq(USER_ID), isNull())).thenReturn(0);

        Result<Integer> result = service.execute(new RevokeAllDevicesOfUserCommand(USER_ID));

        assertThat(result.requireData()).isZero();
        org.mockito.Mockito.verify(refreshTokenRepository).revokeAllByUserId(USER_ID, RefreshTokenRevokedReasonEnum.ADMIN);
    }

    @Test
    void failureOnDevicesStopsBeforeRevokingTokens() {
        QueryTimeoutException timeout = new QueryTimeoutException("timeout");
        when(deviceRepository.revokeAllByUserId(eq(USER_ID), isNull())).thenThrow(timeout);

        assertThatThrownBy(() -> service.execute(new RevokeAllDevicesOfUserCommand(USER_ID))).isSameAs(timeout);
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void nullCommandIsRejectedAndIsTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(deviceRepository, refreshTokenRepository);
        assertThat(RevokeAllDevicesOfUserService.class.getMethod("execute", RevokeAllDevicesOfUserCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isTrue();
    }
}