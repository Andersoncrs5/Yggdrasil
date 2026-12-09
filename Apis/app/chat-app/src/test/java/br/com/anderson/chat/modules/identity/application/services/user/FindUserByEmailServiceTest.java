package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.FindUserByEmailCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindUserByEmailServiceTest {

    private static final String EMAIL = "anderson@example.com";
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 4, 16, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private UserRepository userRepository;

    private FindUserByEmailService service;

    @BeforeEach
    void setUp() {
        service = new FindUserByEmailService(userRepository);
    }

    private static UserEntity user() {
        return UserEntity.register(UUID.randomUUID(), null, EMAIL, "Anderson", NOW).requireData();
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            UserEntity user = user();
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));

            Result<UserEntity> result = service.execute(new FindUserByEmailCommand(EMAIL));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(user);
        }

        @Test
        void queriesTheRepositoryExactlyOnce() {
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user()));

            service.execute(new FindUserByEmailCommand(EMAIL));

            verify(userRepository, times(1)).findByEmail(EMAIL);
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void normalizesCaseAndSurroundingSpaces() {
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user()));

            Result<UserEntity> result = service.execute(new FindUserByEmailCommand("  Anderson@EXAMPLE.com  "));

            assertThat(result.isSuccess()).isTrue();
            verify(userRepository).findByEmail(EMAIL);
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheRepositoryIsEmpty() {
            when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

            Result<UserEntity> result = service.execute(new FindUserByEmailCommand(EMAIL));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("User not found");
            verify(userRepository, times(1)).findByEmail(EMAIL);
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "   ", "\t", "\n"})
        void missingEmailIsRejectedWithoutQuerying(String email) {
            Result<UserEntity> result = service.execute(new FindUserByEmailCommand(email));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("email", List.of("is required"));
            verifyNoInteractions(userRepository);
        }

        @Test
        void tooLongEmailIsRejectedWithoutQuerying() {
            String email = "a".repeat(UserEntity.EMAIL_MAX_LENGTH) + "@x.io";

            Result<UserEntity> result = service.execute(new FindUserByEmailCommand(email));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("email", List.of("exceeds the allowed size"));
            verifyNoInteractions(userRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(userRepository.findByEmail(EMAIL)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindUserByEmailCommand(EMAIL))).isSameAs(timeout);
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
            Method execute = FindUserByEmailService.class.getMethod("execute", FindUserByEmailCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}