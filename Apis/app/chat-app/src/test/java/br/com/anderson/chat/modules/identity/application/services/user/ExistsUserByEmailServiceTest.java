package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.ExistsUserByEmailCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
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

@ExtendWith(MockitoExtension.class)
class ExistsUserByEmailServiceTest {

    private static final String EMAIL = "anderson@example.com";

    @Mock
    private UserRepository userRepository;

    private ExistsUserByEmailService service;

    @BeforeEach
    void setUp() {
        service = new ExistsUserByEmailService(userRepository);
    }

    @Nested
    class Lookup {

        @Test
        void returnsTrueWhenTheEmailIsTaken() {
            when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsUserByEmailCommand(EMAIL));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isTrue();
        }

        @Test
        void returnsFalseWhenTheEmailIsFree() {
            when(userRepository.existsByEmail(EMAIL)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsUserByEmailCommand(EMAIL));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isFalse();
        }

        @Test
        void queriesTheRepositoryExactlyOnce() {
            when(userRepository.existsByEmail(EMAIL)).thenReturn(false);

            service.execute(new ExistsUserByEmailCommand(EMAIL));

            verify(userRepository, times(1)).existsByEmail(EMAIL);
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void normalizesCaseAndSurroundingSpaces() {
            when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsUserByEmailCommand("  Anderson@EXAMPLE.com  "));

            assertThat(result.requireData()).isTrue();
            verify(userRepository).existsByEmail(EMAIL);
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void acceptsAnEmailAtTheMaximumLength() {
            String local = "a".repeat(UserEntity.EMAIL_MAX_LENGTH - "@x.io".length());
            String email = local + "@x.io";
            assertThat(email).hasSize(UserEntity.EMAIL_MAX_LENGTH);
            when(userRepository.existsByEmail(email)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsUserByEmailCommand(email));

            assertThat(result.isSuccess()).isTrue();
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "   ", "\t", "\n"})
        void missingEmailIsRejectedWithoutQuerying(String email) {
            Result<Boolean> result = service.execute(new ExistsUserByEmailCommand(email));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.hasValidationErrors()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("email", java.util.List.of("is required"));
            verifyNoInteractions(userRepository);
        }

        @Test
        void tooLongEmailIsRejectedWithoutQuerying() {
            String email = "a".repeat(UserEntity.EMAIL_MAX_LENGTH) + "@x.io";

            Result<Boolean> result = service.execute(new ExistsUserByEmailCommand(email));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("email", java.util.List.of("exceeds the allowed size"));
            verifyNoInteractions(userRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(userRepository.existsByEmail(EMAIL)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new ExistsUserByEmailCommand(EMAIL))).isSameAs(timeout);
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
            Method execute = ExistsUserByEmailService.class.getMethod("execute", ExistsUserByEmailCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}