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

import br.com.anderson.chat.modules.identity.application.commands.permission.ExistsPermissionByIdCommand;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Method;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class ExistsPermissionByIdServiceTest {

    private static final UUID PERMISSION_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000c1");

    @Mock
    private PermissionRepository permissionRepository;

    private ExistsPermissionByIdService service;

    @BeforeEach
    void setUp() {
        service = new ExistsPermissionByIdService(permissionRepository);
    }

    @Nested
    class Lookup {

        @Test
        void returnsTrueWhenThePermissionExists() {
            when(permissionRepository.existsById(PERMISSION_ID)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsPermissionByIdCommand(PERMISSION_ID));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isTrue();
        }

        @Test
        void returnsFalseWhenThePermissionDoesNotExistOrIsDeleted() {
            when(permissionRepository.existsById(PERMISSION_ID)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsPermissionByIdCommand(PERMISSION_ID));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isFalse();
        }

        @Test
        void queriesExactlyOnceAndIgnoresDeleted() {
            when(permissionRepository.existsById(PERMISSION_ID)).thenReturn(true);

            service.execute(new ExistsPermissionByIdCommand(PERMISSION_ID));

            verify(permissionRepository, times(1)).existsById(PERMISSION_ID);
            verify(permissionRepository, never()).existsByIdWithDeleted(any());
            verifyNoMoreInteractions(permissionRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(permissionRepository.existsById(PERMISSION_ID)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new ExistsPermissionByIdCommand(PERMISSION_ID))).isSameAs(timeout);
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
            Method execute = ExistsPermissionByIdService.class.getMethod("execute", ExistsPermissionByIdCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}