package br.com.anderson.chat.modules.identity.application.services.userrole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.userrole.DeleteUserRoleByCodesCommand;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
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
class DeleteUserRoleByCodesServiceTest {

    private static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");
    private static final String ROLE = "MODERATOR";

    @Mock
    private UserRoleRepository repository;

    private DeleteUserRoleByCodesService service;

    @BeforeEach
    void setUp() {
        service = new DeleteUserRoleByCodesService(repository);
    }

    @Nested
    class Revoked {

        @Test
        void returnsOkWhenTheLinkIsRevoked() {
            when(repository.revoke(USER_ID, ROLE)).thenReturn(true);

            Result<Void> result = service.execute(new DeleteUserRoleByCodesCommand(USER_ID, ROLE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
        }

        @Test
        void revokesWithTheExactUserAndNormalizedCodeOnlyOnce() {
            when(repository.revoke(USER_ID, ROLE)).thenReturn(true);

            service.execute(new DeleteUserRoleByCodesCommand(USER_ID, "  moderator  "));

            verify(repository, times(1)).revoke(USER_ID, ROLE);
            verify(repository, never()).findActive(any(), any());
            verify(repository, never()).revokeAllByUserId(any());
            verify(repository, never()).revokeAllByRoleCode(any());
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenNothingWasRevoked() {
            when(repository.revoke(USER_ID, ROLE)).thenReturn(false);

            Result<Void> result = service.execute(new DeleteUserRoleByCodesCommand(USER_ID, ROLE));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("User role not found");
        }
    }

    @Nested
    class InvalidInput {

        @Test
        void invalidCodeIsRejectedWithoutRevoking() {
            Result<Void> result = service.execute(new DeleteUserRoleByCodesCommand(USER_ID, "ADMIN-ROLE"));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsOnlyKeys("roleCode");
            verifyNoInteractions(repository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(repository.revoke(USER_ID, ROLE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new DeleteUserRoleByCodesCommand(USER_ID, ROLE)))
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
            Method execute = DeleteUserRoleByCodesService.class.getMethod("execute", DeleteUserRoleByCodesCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}