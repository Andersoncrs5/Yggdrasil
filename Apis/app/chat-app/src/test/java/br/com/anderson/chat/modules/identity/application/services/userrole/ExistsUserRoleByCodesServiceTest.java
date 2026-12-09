package br.com.anderson.chat.modules.identity.application.services.userrole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.userrole.ExistsUserRoleByCodesCommand;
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
class ExistsUserRoleByCodesServiceTest {

    private static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");
    private static final String ROLE = "MODERATOR";

    @Mock
    private UserRoleRepository repository;

    private ExistsUserRoleByCodesService service;

    @BeforeEach
    void setUp() {
        service = new ExistsUserRoleByCodesService(repository);
    }

    @Nested
    class Lookup {

        @Test
        void returnsTrueWhenTheLinkIsActive() {
            when(repository.existsActive(USER_ID, ROLE)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsUserRoleByCodesCommand(USER_ID, ROLE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isTrue();
        }

        @Test
        void returnsFalseWhenThereIsNoActiveLink() {
            when(repository.existsActive(USER_ID, ROLE)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsUserRoleByCodesCommand(USER_ID, ROLE));

            assertThat(result.requireData()).isFalse();
        }

        @Test
        void queriesWithTheExactUserAndNormalizedCodeOnlyOnce() {
            when(repository.existsActive(USER_ID, ROLE)).thenReturn(true);

            service.execute(new ExistsUserRoleByCodesCommand(USER_ID, " Moderator "));

            verify(repository, times(1)).existsActive(USER_ID, ROLE);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class InvalidInput {

        @Test
        void blankCodeIsRejectedWithoutQuerying() {
            Result<Boolean> result = service.execute(new ExistsUserRoleByCodesCommand(USER_ID, "   "));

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
            when(repository.existsActive(USER_ID, ROLE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new ExistsUserRoleByCodesCommand(USER_ID, ROLE))).isSameAs(timeout);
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
            Method execute = ExistsUserRoleByCodesService.class.getMethod("execute", ExistsUserRoleByCodesCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}