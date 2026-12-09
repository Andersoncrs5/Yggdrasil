package br.com.anderson.chat.modules.identity.application.services.permission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.permission.FindPermissionByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindPermissionByIdServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 15, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID PERMISSION_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000c1");
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");
    private static final String CODE = "report:read";

    @Mock
    private PermissionRepository permissionRepository;

    private FindPermissionByIdService service;

    @BeforeEach
    void setUp() {
        service = new FindPermissionByIdService(permissionRepository);
    }

    private static PermissionEntity permission() {
        return PermissionEntity.create(
                PERMISSION_ID,
                CODE,
                new PermissionEntity.Details("Read reports", "Allows reading reports", 5, null),
                ADMIN_ID,
                NOW).requireData();
    }

    private static FindPermissionByIdCommand command() {
        return new FindPermissionByIdCommand(PERMISSION_ID);
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            PermissionEntity permission = permission();
            when(permissionRepository.findById(PERMISSION_ID)).thenReturn(Optional.of(permission));

            Result<PermissionEntity> result = service.execute(command());

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.isFailure()).isFalse();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(permission);
        }

        @Test
        void returnsThePermissionUnchanged() {
            when(permissionRepository.findById(PERMISSION_ID)).thenReturn(Optional.of(permission()));

            PermissionEntity found = service.execute(command()).requireData();

            assertThat(found.getId()).isEqualTo(PERMISSION_ID);
            assertThat(found.getCode()).isEqualTo(CODE);
            assertThat(found.getResource()).isEqualTo("report");
            assertThat(found.getAction()).isEqualTo("read");
            assertThat(found.getName()).isEqualTo("Read reports");
            assertThat(found.getDescription()).isEqualTo("Allows reading reports");
            assertThat(found.getDisplayOrder()).isEqualTo(5);
            assertThat(found.getCreatedBy()).isEqualTo(ADMIN_ID);
        }

        @Test
        void inactivePermissionIsStillFound() {
            PermissionEntity inactive = permission();
            assertThat(inactive.deactivate(NOW).isSuccess()).isTrue();
            when(permissionRepository.findById(PERMISSION_ID)).thenReturn(Optional.of(inactive));

            Result<PermissionEntity> result = service.execute(command());

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().isActive()).isFalse();
        }

        @Test
        void passesTheExactIdAndQueriesOnlyOnce() {
            when(permissionRepository.findById(PERMISSION_ID)).thenReturn(Optional.of(permission()));
            ArgumentCaptor<UUID> captor = ArgumentCaptor.forClass(UUID.class);

            service.execute(command());

            verify(permissionRepository, times(1)).findById(captor.capture());
            assertThat(captor.getValue()).isEqualTo(PERMISSION_ID);
            verifyNoMoreInteractions(permissionRepository);
        }

        @Test
        void neverLooksUpDeletedPermissions() {
            when(permissionRepository.findById(PERMISSION_ID)).thenReturn(Optional.of(permission()));

            service.execute(command());

            verify(permissionRepository, never()).findByIdWithDeleted(any());
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheRepositoryIsEmpty() {
            when(permissionRepository.findById(PERMISSION_ID)).thenReturn(Optional.empty());

            Result<PermissionEntity> result = service.execute(command());

            assertThat(result.isFailure()).isTrue();
            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Permission not found");
        }

        @Test
        void doesNotFallBackToAnotherLookup() {
            when(permissionRepository.findById(PERMISSION_ID)).thenReturn(Optional.empty());

            service.execute(command());

            verify(permissionRepository, times(1)).findById(PERMISSION_ID);
            verifyNoMoreInteractions(permissionRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(permissionRepository.findById(PERMISSION_ID)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(command()))
                    .isSameAs(timeout)
                    .hasNoCause();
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
        void executeIsNotTransactional() throws NoSuchMethodException {
            Method execute = FindPermissionByIdService.class.getMethod("execute", FindPermissionByIdCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}