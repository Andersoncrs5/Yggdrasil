package br.com.anderson.chat.modules.identity.application.services.role;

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

import br.com.anderson.chat.modules.identity.application.commands.roles.DeleteRoleByIdCommand;
import br.com.anderson.chat.modules.identity.application.services.roles.DeleteRoleByIdService;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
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
class DeleteRoleByIdServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-07T13:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);
    private static final OffsetDateTime EARLIER = NOW.minusDays(1);

    private static final UUID ROLE_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000b1");
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private RoleRepository roleRepository;

    private Clock clock;

    private DeleteRoleByIdService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new DeleteRoleByIdService(roleRepository, clock);
    }

    private static RoleEntity customRole() {
        return RoleEntity.create(
                ROLE_ID,
                "MODERATOR",
                new RoleEntity.Details("Moderator", null, 0, null, null),
                ADMIN_ID,
                EARLIER).requireData();
    }

    private static RoleEntity systemRole() {
        return RoleEntity.builder()
                .id(ROLE_ID)
                .version(0)
                .createdAt(EARLIER)
                .updatedAt(EARLIER)
                .code("USER")
                .name("User")
                .displayOrder(0)
                .active(true)
                .system(true)
                .build();
    }

    private static DeleteRoleByIdCommand command(long version) {
        return new DeleteRoleByIdCommand(ROLE_ID, version);
    }

    private void updateReturnsWhatItReceives() {
        when(roleRepository.update(any(RoleEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class Success {

        @Test
        void returnsOk() {
            RoleEntity role = customRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));
            updateReturnsWhatItReceives();

            Result<Void> result = service.execute(command(role.getVersion()));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
        }

        @Test
        void marksTheRoleAsDeletedWithTheInjectedClock() {
            RoleEntity role = customRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));
            updateReturnsWhatItReceives();

            service.execute(command(role.getVersion()));

            assertThat(role.isDeleted()).isTrue();
            assertThat(role.getDeletedAt()).isEqualTo(NOW);
            assertThat(role.isEffective()).isFalse();
        }

        @Test
        void persistsTheSameInstanceThatWasLocked() {
            RoleEntity role = customRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));
            updateReturnsWhatItReceives();

            service.execute(command(role.getVersion()));

            verify(roleRepository, times(1)).update(same(role));
        }

        @Test
        void locksThenReadsTheClockThenUpdatesAndNothingElse() {
            RoleEntity role = customRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));
            updateReturnsWhatItReceives();

            service.execute(command(role.getVersion()));

            InOrder order = inOrder(roleRepository, clock);
            order.verify(roleRepository).findByIdForUpdate(ROLE_ID);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(roleRepository).update(role);
            verifyNoMoreInteractions(roleRepository);
        }

        @Test
        void neverUsesTheOldShortcuts() {
            RoleEntity role = customRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));
            updateReturnsWhatItReceives();

            service.execute(command(role.getVersion()));

            verify(roleRepository, never()).softDeleteById(any(), anyLong());
            verify(roleRepository, never()).findByIdAndVersionForUpdate(any(), anyLong());
            verify(roleRepository, never()).findById(any());
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundAndNeverUpdates() {
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.empty());

            Result<Void> result = service.execute(command(0));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Role not found");
            verify(roleRepository, times(1)).findByIdForUpdate(ROLE_ID);
            verify(roleRepository, never()).update(any());
            verifyNoMoreInteractions(roleRepository);
        }

        @Test
        void doesNotReadTheClock() {
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.empty());

            service.execute(command(0));

            verify(clock, never()).instant();
        }
    }

    @Nested
    class VersionConflict {

        @Test
        void returnsConflictWhenTheVersionIsStale() {
            RoleEntity role = customRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));

            Result<Void> result = service.execute(command(role.getVersion() + 1));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("Role was modified by another request");
        }

        @Test
        void leavesTheRoleUntouchedAndNeverUpdates() {
            RoleEntity role = customRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));

            service.execute(command(role.getVersion() + 1));

            assertThat(role.isDeleted()).isFalse();
            assertThat(role.getUpdatedAt()).isEqualTo(EARLIER);
            verify(roleRepository, never()).update(any());
            verify(clock, never()).instant();
        }
    }

    @Nested
    class SystemRole {

        @Test
        void returnsConflictFromTheEntity() {
            RoleEntity role = systemRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));

            Result<Void> result = service.execute(command(role.getVersion()));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("System roles cannot be deleted");
        }

        @Test
        void isNeitherDeletedNorPersisted() {
            RoleEntity role = systemRole();
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));

            service.execute(command(role.getVersion()));

            assertThat(role.isDeleted()).isFalse();
            assertThat(role.getDeletedAt()).isNull();
            verify(roleRepository, never()).update(any());
            verify(roleRepository, never()).softDeleteById(any(), anyLong());
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionFromTheLockPropagatesAndNothingElseHappens() {
            IllegalStateException noTransaction = new IllegalStateException("findByIdForUpdate requires an active transaction");
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenThrow(noTransaction);

            assertThatThrownBy(() -> service.execute(command(0)))
                    .isSameAs(noTransaction)
                    .hasNoCause();
            verify(roleRepository, never()).update(any());
        }

        @Test
        void optimisticLockFailureFromUpdatePropagatesUnchanged() {
            RoleEntity role = customRole();
            OptimisticLockingFailureException stale = new OptimisticLockingFailureException("stale");
            when(roleRepository.findByIdForUpdate(ROLE_ID)).thenReturn(Optional.of(role));
            when(roleRepository.update(role)).thenThrow(stale);

            assertThatThrownBy(() -> service.execute(command(role.getVersion()))).isSameAs(stale);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingTheRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(roleRepository);
        }

        @Test
        void executeIsTransactionalAndWritable() throws NoSuchMethodException {
            Method execute = DeleteRoleByIdService.class.getMethod("execute", DeleteRoleByIdCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}