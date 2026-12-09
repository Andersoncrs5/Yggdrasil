package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.DeleteRolePermissionByCodesCommand;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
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

@ExtendWith(MockitoExtension.class)
class DeleteRolePermissionByCodesServiceTest {

    private static final String ROLE = "MODERATOR";
    private static final String PERMISSION = "report:read";

    @Mock
    private RolePermissionRepository repository;

    private DeleteRolePermissionByCodesService service;

    @BeforeEach
    void setUp() {
        service = new DeleteRolePermissionByCodesService(repository);
    }

    @Nested
    class Revoked {

        @Test
        void returnsOkWhenTheLinkIsRevoked() {
            when(repository.revoke(ROLE, PERMISSION)).thenReturn(true);

            Result<Void> result = service.execute(new DeleteRolePermissionByCodesCommand(ROLE, PERMISSION));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
        }

        @Test
        void revokesWithNormalizedCodesExactlyOnceAndNothingElse() {
            when(repository.revoke(ROLE, PERMISSION)).thenReturn(true);

            service.execute(new DeleteRolePermissionByCodesCommand(" moderator ", " REPORT:read "));

            verify(repository, times(1)).revoke(ROLE, PERMISSION);
            verify(repository, never()).findActive(any(), any());
            verify(repository, never()).forceDeleteById(any());
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenNothingWasRevoked() {
            when(repository.revoke(ROLE, PERMISSION)).thenReturn(false);

            Result<Void> result = service.execute(new DeleteRolePermissionByCodesCommand(ROLE, PERMISSION));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Role permission not found");
        }
    }

    @Nested
    class InvalidInput {

        @Test
        void invalidCodesAreRejectedWithoutRevoking() {
            Result<Void> result = service.execute(new DeleteRolePermissionByCodesCommand("ADMIN-ROLE", "report read"));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsOnlyKeys("roleCode", "permissionCode");
            verifyNoInteractions(repository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(repository.revoke(ROLE, PERMISSION)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new DeleteRolePermissionByCodesCommand(ROLE, PERMISSION)))
                    .isSameAs(timeout);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingTheRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(repository);
        }

        @Test
        void executeIsTransactionalAndWritable() throws NoSuchMethodException {
            Method execute = DeleteRolePermissionByCodesService.class
                    .getMethod("execute", DeleteRolePermissionByCodesCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}