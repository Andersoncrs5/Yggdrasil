package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.ExistsRolePermissionByCodesCommand;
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
class ExistsRolePermissionByCodesServiceTest {

    private static final String ROLE = "MODERATOR";
    private static final String PERMISSION = "report:read";

    @Mock
    private RolePermissionRepository repository;

    private ExistsRolePermissionByCodesService service;

    @BeforeEach
    void setUp() {
        service = new ExistsRolePermissionByCodesService(repository);
    }

    @Nested
    class Lookup {

        @Test
        void returnsTrueWhenTheLinkIsActive() {
            when(repository.existsActive(ROLE, PERMISSION)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsRolePermissionByCodesCommand(ROLE, PERMISSION));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isTrue();
        }

        @Test
        void returnsFalseWhenThereIsNoActiveLink() {
            when(repository.existsActive(ROLE, PERMISSION)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsRolePermissionByCodesCommand(ROLE, PERMISSION));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isFalse();
        }

        @Test
        void queriesWithNormalizedCodesExactlyOnce() {
            when(repository.existsActive(ROLE, PERMISSION)).thenReturn(true);

            service.execute(new ExistsRolePermissionByCodesCommand(" moderator ", " Report:READ "));

            verify(repository, times(1)).existsActive(ROLE, PERMISSION);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class InvalidInput {

        @Test
        void invalidCodesAreRejectedWithoutQuerying() {
            Result<Boolean> result = service.execute(new ExistsRolePermissionByCodesCommand("", ":read"));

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
            when(repository.existsActive(ROLE, PERMISSION)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new ExistsRolePermissionByCodesCommand(ROLE, PERMISSION)))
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
        void executeIsNotTransactional() throws NoSuchMethodException {
            Method execute = ExistsRolePermissionByCodesService.class
                    .getMethod("execute", ExistsRolePermissionByCodesCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}