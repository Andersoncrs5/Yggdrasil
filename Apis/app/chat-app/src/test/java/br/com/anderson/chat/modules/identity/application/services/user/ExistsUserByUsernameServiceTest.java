package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.ExistsUserByUsernameCommand;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Method;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class ExistsUserByUsernameServiceTest {

    private static final String USERNAME = "anderson_1";
    private static final String FORMAT_MESSAGE = "must have 5 to 32 characters: lowercase letters, digits or underscore";

    @Mock
    private UserRepository userRepository;

    private ExistsUserByUsernameService service;

    @BeforeEach
    void setUp() {
        service = new ExistsUserByUsernameService(userRepository);
    }

    @Nested
    class Lookup {

        @Test
        void returnsTrueWhenTheUsernameIsTaken() {
            when(userRepository.existsByUsername(USERNAME)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsUserByUsernameCommand(USERNAME));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isTrue();
        }

        @Test
        void returnsFalseWhenTheUsernameIsFree() {
            when(userRepository.existsByUsername(USERNAME)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsUserByUsernameCommand(USERNAME));

            assertThat(result.requireData()).isFalse();
        }

        @Test
        void queriesTheRepositoryExactlyOnce() {
            when(userRepository.existsByUsername(USERNAME)).thenReturn(false);

            service.execute(new ExistsUserByUsernameCommand(USERNAME));

            verify(userRepository, times(1)).existsByUsername(USERNAME);
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void normalizesCaseAndSurroundingSpacesBeforeValidating() {
            when(userRepository.existsByUsername(USERNAME)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsUserByUsernameCommand("  Anderson_1  "));

            assertThat(result.requireData()).isTrue();
            verify(userRepository).existsByUsername(USERNAME);
            verifyNoMoreInteractions(userRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"abcde", "a_b_c", "12345", "user_name_with_exactly_32_chars_"})
        void acceptsValidBoundaryUsernames(String username) {
            when(userRepository.existsByUsername(username)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsUserByUsernameCommand(username));

            assertThat(result.isSuccess()).isTrue();
            verify(userRepository).existsByUsername(username);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "   ", "\t"})
        void missingUsernameIsRejectedWithoutQuerying(String username) {
            Result<Boolean> result = service.execute(new ExistsUserByUsernameCommand(username));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("username", List.of("is required"));
            verifyNoInteractions(userRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "abcd",
                "user_name_with_more_than_32_chars",
                "user-name",
                "user.name",
                "user name",
                "usér_name",
                "user@name"
        })
        void invalidFormatIsRejectedWithoutQuerying(String username) {
            Result<Boolean> result = service.execute(new ExistsUserByUsernameCommand(username));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("username", List.of(FORMAT_MESSAGE));
            verifyNoInteractions(userRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(userRepository.existsByUsername(USERNAME)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new ExistsUserByUsernameCommand(USERNAME))).isSameAs(timeout);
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
        void executeIsNotTransactional() throws NoSuchMethodException {
            Method execute = ExistsUserByUsernameService.class.getMethod("execute", ExistsUserByUsernameCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}