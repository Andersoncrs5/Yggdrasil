package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.OTHER_USER_ID;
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

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeDeviceCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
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
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class RevokeDeviceServiceTest {

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RevokeDeviceService service;

    @BeforeEach
    void setUp() {
        service = new RevokeDeviceService(deviceRepository, refreshTokenRepository,
                Clock.fixed(Instant.parse("2026-12-08T18:00:00Z"), ZoneOffset.UTC));
    }

    private static RevokeDeviceCommand command() {
        return new RevokeDeviceCommand(USER_ID, DEVICE_ID);
    }

    @Test
    void revokesTheDeviceAndItsRefreshTokensInOrder() {
        DeviceEntity device = DeviceTestData.device();
        when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
        when(deviceRepository.update(device)).thenReturn(device);

        Result<Void> result = service.execute(command());

        assertThat(result.isSuccess()).isTrue();
        assertThat(device.isActive()).isFalse();
        assertThat(device.getRevokedAt()).isNotNull();

        InOrder order = inOrder(deviceRepository, refreshTokenRepository);
        order.verify(deviceRepository).findByIdForUpdate(DEVICE_ID);
        order.verify(deviceRepository).update(device);
        order.verify(refreshTokenRepository).revokeAllByDeviceId(DEVICE_ID, RefreshTokenRevokedReasonEnum.DEVICE_REVOKED);
        verifyNoMoreInteractions(deviceRepository, refreshTokenRepository);
    }

    @Test
    void deviceOfAnotherUserReturnsNotFoundAndNoTokenIsRevoked() {
        DeviceEntity foreign = DeviceTestData.device(DEVICE_ID, OTHER_USER_ID);
        when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(foreign));

        Result<Void> result = service.execute(command());

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(foreign.isActive()).isTrue();
        verify(deviceRepository, never()).update(any());
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void alreadyRevokedDeviceReturnsNotFound() {
        when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(DeviceTestData.revokedDevice()));

        assertThat(service.execute(command()).getStatus()).isEqualTo(404);
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void failureOnUpdateStopsBeforeRevokingTokens() {
        DeviceEntity device = DeviceTestData.device();
        OptimisticLockingFailureException stale = new OptimisticLockingFailureException("stale");
        when(deviceRepository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
        when(deviceRepository.update(device)).thenThrow(stale);

        assertThatThrownBy(() -> service.execute(command())).isSameAs(stale);
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void nullCommandIsRejectedAndIsTransactional() throws NoSuchMethodException {
        assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(deviceRepository, refreshTokenRepository);
        assertThat(RevokeDeviceService.class.getMethod("execute", RevokeDeviceCommand.class)
                .isAnnotationPresent(ResultTransaction.class)).isTrue();
    }
}