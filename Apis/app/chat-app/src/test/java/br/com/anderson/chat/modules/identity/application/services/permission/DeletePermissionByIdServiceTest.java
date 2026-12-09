package br.com.anderson.chat.modules.identity.application.services.permission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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

import br.com.anderson.chat.modules.identity.application.commands.permission.DeletePermissionByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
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
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class DeletePermissionByIdServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-08T15:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);
    private static final OffsetDateTime EARLIER = NOW.minusDays(1);

    private static final UUID PERMISSION_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000c1");
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private PermissionRepository permissionRepository;

    private Clock clock;

    private DeletePermissionByIdService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new DeletePermissionByIdService(permissionRepository, clock);
    }

    private static PermissionEntity customPermission() {
        return PermissionEntity.create(PERMISSION_ID, "report:read",
                new PermissionEntity.Details("Read reports", null, 0, null), ADMIN_ID, EARLIER).requireData();
    }

    private static PermissionEntity systemPermission() {
        return PermissionEntity.builder()
                .id(PERMISSION_ID)
                .version(0)
                .createdAt(EARLIER)
                .updatedAt(EARLIER)
                .code("report:review")
                .name("Review reports")
                .displayOrder(0)
                .active(true)
                .system(true)
                .build();
    }

    private static DeletePermissionByIdCommand command(long version) {
        return new DeletePermissionByIdCommand(PERMISSION_ID, version);
    }

    private PermissionEntity givenLocked(PermissionEntity permission) {
        when(permissionRepository.findByIdForUpdate(PERMISSION_ID)).thenReturn(Optional.of(permission));
        return permission;
    }

    private void updateReturnsWhatItReceives() {
        when(permissionRepository.update(any(PermissionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class Success {

        @Test
        void returnsOkAndMarksThePermissionAsDeleted() {
            PermissionEntity permission = givenLocked(customPermission());
            updateReturnsWhatItReceives();

            Result<Void> result = service.execute(command(permission.getVersion()));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(permission.isDeleted()).isTrue();
            assertThat(permission.getDeletedAt()).isEqualTo(NOW);
        }

        @Test
        void persistsTheSameInstanceThatWasLocked() {
            PermissionEntity permission = givenLocked(customPermission());
            updateReturnsWhatItReceives();

            service.execute(command(permission.getVersion()));

            verify(permissionRepository, times(1)).update(same(permission));
        }

        @Test
        void locksThenReadsTheClockThenUpdatesAndNothingElse() {
            PermissionEntity permission = givenLocked(customPermission());
            updateReturnsWhatItReceives();

            service.execute(command(permission.getVersion()));

            InOrder order = inOrder(permissionRepository, clock);
            order.verify(permissionRepository).findByIdForUpdate(PERMISSION_ID);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(permissionRepository).update(permission);
            verifyNoMoreInteractions(permissionRepository);
        }

        @Test
        void neverUsesTheShortcuts() {
            PermissionEntity permission = givenLocked(customPermission());
            updateReturnsWhatItReceives();

            service.execute(command(permission.getVersion()));

            verify(permissionRepository, never()).softDeleteById(any(), anyLong());
            verify(permissionRepository, never()).findByIdAndVersionForUpdate(any(), anyLong());
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundAndNeverUpdates() {
            when(permissionRepository.findByIdForUpdate(PERMISSION_ID)).thenReturn(Optional.empty());

            Result<Void> result = service.execute(command(0));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Permission not found");
            verify(permissionRepository, never()).update(any());
            verify(clock, never()).instant();
        }
    }

    @Nested
    class VersionConflict {

        @Test
        void returnsConflictAndLeavesThePermissionUntouched() {
            PermissionEntity permission = givenLocked(customPermission());

            Result<Void> result = service.execute(command(permission.getVersion() + 1));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Permission was modified by another request");
            assertThat(permission.isDeleted()).isFalse();
            verify(permissionRepository, never()).update(any());
            verify(clock, never()).instant();
        }
    }

    @Nested
    class SystemPermission {

        @Test
        void returnsConflictFromTheEntityAndIsNotDeleted() {
            PermissionEntity permission = givenLocked(systemPermission());

            Result<Void> result = service.execute(command(permission.getVersion()));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(permission.isDeleted()).isFalse();
            verify(permissionRepository, never()).update(any());
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionFromTheLockPropagatesAndNothingElseHappens() {
            IllegalStateException noTransaction = new IllegalStateException("findByIdForUpdate requires an active transaction");
            when(permissionRepository.findByIdForUpdate(PERMISSION_ID)).thenThrow(noTransaction);

            assertThatThrownBy(() -> service.execute(command(0))).isSameAs(noTransaction).hasNoCause();
            verify(permissionRepository, never()).update(any());
        }

        @Test
        void optimisticLockFailureFromUpdatePropagatesUnchanged() {
            PermissionEntity permission = givenLocked(customPermission());
            OptimisticLockingFailureException stale = new OptimisticLockingFailureException("stale");
            when(permissionRepository.update(permission)).thenThrow(stale);

            assertThatThrownBy(() -> service.execute(command(permission.getVersion()))).isSameAs(stale);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingTheRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(permissionRepository);
        }

        @Test
        void executeIsTransactionalAndWritable() throws NoSuchMethodException {
            Method execute = DeletePermissionByIdService.class.getMethod("execute", DeletePermissionByIdCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}