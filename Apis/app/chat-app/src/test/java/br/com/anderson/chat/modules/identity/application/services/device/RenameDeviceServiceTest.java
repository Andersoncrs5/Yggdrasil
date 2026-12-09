package br.com.anderson.chat.modules.identity.application.services.device;

import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.DEVICE_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.EARLIER;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.OTHER_USER_ID;
import static br.com.anderson.chat.modules.identity.application.services.device.DeviceTestData.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.device.RenameDeviceCommand;
import br.com.anderson.chat.modules.identity.application.dto.device.request.RenameDeviceDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class RenameDeviceServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-08T18:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);

    @Mock
    private DeviceRepository repository;

    private Clock clock;

    private RenameDeviceService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new RenameDeviceService(repository, clock);
    }

    private static RenameDeviceCommand command(long version, String name) {
        return new RenameDeviceCommand(USER_ID, DEVICE_ID, new RenameDeviceDTO(version, name));
    }

    private DeviceEntity givenLocked(DeviceEntity device) {
        when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.of(device));
        return device;
    }

    @Nested
    class Success {

        @Test
        void renamesTouchesAndPersistsTheLockedInstance() {
            DeviceEntity device = givenLocked(DeviceTestData.device());
            when(repository.update(device)).thenReturn(device);

            Result<DeviceEntity> result = service.execute(command(device.getVersion(), "Work phone"));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(device.getName()).isEqualTo("Work phone");
            assertThat(device.getUpdatedAt()).isEqualTo(NOW);
            verify(repository, times(1)).update(same(device));
        }

        @Test
        void locksThenReadsTheClockThenUpdates() {
            DeviceEntity device = givenLocked(DeviceTestData.device());
            when(repository.update(device)).thenReturn(device);

            service.execute(command(device.getVersion(), "Work phone"));

            InOrder order = inOrder(repository, clock);
            order.verify(repository).findByIdForUpdate(DEVICE_ID);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(repository).update(device);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void missingDeviceReturnsNotFound() {
            when(repository.findByIdForUpdate(DEVICE_ID)).thenReturn(Optional.empty());

            Result<DeviceEntity> result = service.execute(command(0, "Work phone"));

            assertThat(result.getStatus()).isEqualTo(404);
            verify(repository, never()).update(any());
        }

        @Test
        void deviceOfAnotherUserReturnsNotFoundAndIsUntouched() {
            DeviceEntity foreign = givenLocked(DeviceTestData.device(DEVICE_ID, OTHER_USER_ID));

            Result<DeviceEntity> result = service.execute(command(foreign.getVersion(), "Mine now"));

            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(foreign.getName()).isEqualTo("Pixel");
            verify(repository, never()).update(any());
        }

        @Test
        void revokedDeviceReturnsNotFound() {
            givenLocked(DeviceTestData.revokedDevice());

            assertThat(service.execute(command(1, "Work phone")).getStatus()).isEqualTo(404);
            verify(repository, never()).update(any());
        }
    }

    @Nested
    class VersionConflict {

        @Test
        void staleVersionReturnsConflictAndLeavesTheDeviceUntouched() {
            DeviceEntity device = givenLocked(DeviceTestData.device());

            Result<DeviceEntity> result = service.execute(command(device.getVersion() + 1, "Work phone"));

            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Device was modified by another request");
            assertThat(device.getName()).isEqualTo("Pixel");
            assertThat(device.getUpdatedAt()).isEqualTo(EARLIER);
            verify(repository, never()).update(any());
            verify(clock, never()).instant();
        }
    }

    @Nested
    class Failure {

        @Test
        void optimisticLockFailurePropagatesUnchanged() {
            DeviceEntity device = givenLocked(DeviceTestData.device());
            OptimisticLockingFailureException stale = new OptimisticLockingFailureException("stale");
            when(repository.update(device)).thenThrow(stale);

            assertThatThrownBy(() -> service.execute(command(device.getVersion(), "Work phone"))).isSameAs(stale);
        }

        @Test
        void nullCommandIsRejectedAndIsTransactional() throws NoSuchMethodException {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
            verifyNoInteractions(repository);

            Method execute = RenameDeviceService.class.getMethod("execute", RenameDeviceCommand.class);
            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}