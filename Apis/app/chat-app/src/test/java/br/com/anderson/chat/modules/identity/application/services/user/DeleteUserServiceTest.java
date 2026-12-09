package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.DeleteUserCommand;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Method;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class DeleteUserServiceTest {

    private static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");
    private static final long VERSION = 3L;

    @Mock
    private UserRepository userRepository;

    private DeleteUserService service;

    @BeforeEach
    void setUp() {
        service = new DeleteUserService(userRepository);
    }

    private static DeleteUserCommand command() {
        return new DeleteUserCommand(USER_ID, VERSION);
    }

    @Nested
    class Success {

        @Test
        void returnsOkWhenTheUserIsDeleted() {
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(true);

            Result<Void> result = service.execute(command());

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.isFailure()).isFalse();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getErrors()).isEmpty();
        }

        @Test
        void passesTheExactIdAndVersionToTheRepository() {
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(true);

            service.execute(command());

            verify(userRepository, times(1)).softDeleteById(USER_ID, VERSION);
        }

        @Test
        void doesNotQueryExistenceWhenTheDeleteSucceeds() {
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(true);

            service.execute(command());

            verify(userRepository, never()).existsById(any());
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class VersionConflict {

        @Test
        void returnsConflictWhenTheUserExistsWithAnotherVersion() {
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(false);
            when(userRepository.existsById(USER_ID)).thenReturn(true);

            Result<Void> result = service.execute(command());

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getFirstError()).isEqualTo("User was modified by another request");
        }

        @Test
        void checksExistenceOnlyAfterTheDeleteFails() {
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(false);
            when(userRepository.existsById(USER_ID)).thenReturn(true);

            service.execute(command());

            InOrder order = inOrder(userRepository);
            order.verify(userRepository).softDeleteById(USER_ID, VERSION);
            order.verify(userRepository).existsById(USER_ID);
            order.verifyNoMoreInteractions();
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheUserDoesNotExist() {
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(false);
            when(userRepository.existsById(USER_ID)).thenReturn(false);

            Result<Void> result = service.execute(command());

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("User not found");
        }

        @Test
        void queriesEachRepositoryMethodExactlyOnce() {
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(false);
            when(userRepository.existsById(USER_ID)).thenReturn(false);

            service.execute(command());

            verify(userRepository, times(1)).softDeleteById(USER_ID, VERSION);
            verify(userRepository, times(1)).existsById(USER_ID);
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionFromDeletePropagatesUnchangedAndStopsTheFlow() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(command())).isSameAs(timeout);

            verify(userRepository, never()).existsById(any());
        }

        @Test
        void exceptionFromExistsPropagatesUnchanged() {
            IllegalStateException boom = new IllegalStateException("boom");
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(false);
            when(userRepository.existsById(USER_ID)).thenThrow(boom);

            assertThatThrownBy(() -> service.execute(command()))
                    .isExactlyInstanceOf(IllegalStateException.class)
                    .isSameAs(boom)
                    .hasNoCause();
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingTheRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(userRepository);
        }

        @Test
        void executeIsTransactionalAndWritable() throws NoSuchMethodException {
            Method execute = DeleteUserService.class.getMethod("execute", DeleteUserCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }

        @Test
        void neverDeletesWithADifferentVersion() {
            when(userRepository.softDeleteById(USER_ID, VERSION)).thenReturn(true);

            service.execute(command());

            verify(userRepository, times(1)).softDeleteById(any(), anyLong());
            verify(userRepository, times(1)).softDeleteById(USER_ID, VERSION);
        }
    }
}