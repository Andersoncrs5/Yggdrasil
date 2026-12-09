package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.FindUserByPhoneCommand;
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
class FindUserByPhoneServiceTest {

    private static final String PHONE = "+5586995392456";
    private static final String FORMAT_MESSAGE = "must be in E.164 format, e.g. +5586999999999";
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 4, 16, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private UserRepository userRepository;

    private FindUserByPhoneService service;

    @BeforeEach
    void setUp() {
        service = new FindUserByPhoneService(userRepository);
    }

    private static UserEntity user() {
        return UserEntity.register(UUID.randomUUID(), PHONE, null, "Anderson", NOW).requireData();
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            UserEntity user = user();
            when(userRepository.findByPhone(PHONE)).thenReturn(Optional.of(user));

            Result<UserEntity> result = service.execute(new FindUserByPhoneCommand(PHONE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(user);
        }

        @Test
        void queriesTheRepositoryExactlyOnce() {
            when(userRepository.findByPhone(PHONE)).thenReturn(Optional.of(user()));

            service.execute(new FindUserByPhoneCommand(PHONE));

            verify(userRepository, times(1)).findByPhone(PHONE);
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void stripsSurroundingSpaces() {
            when(userRepository.findByPhone(PHONE)).thenReturn(Optional.of(user()));

            Result<UserEntity> result = service.execute(new FindUserByPhoneCommand("  " + PHONE + "  "));

            assertThat(result.isSuccess()).isTrue();
            verify(userRepository).findByPhone(PHONE);
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheRepositoryIsEmpty() {
            when(userRepository.findByPhone(PHONE)).thenReturn(Optional.empty());

            Result<UserEntity> result = service.execute(new FindUserByPhoneCommand(PHONE));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("User not found");
            verify(userRepository, times(1)).findByPhone(PHONE);
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "   ", "\t"})
        void missingPhoneIsRejectedWithoutQuerying(String phone) {
            Result<UserEntity> result = service.execute(new FindUserByPhoneCommand(phone));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("phone", List.of("is required"));
            verifyNoInteractions(userRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "5586995392456",
                "+0586995392456",
                "+1234567",
                "+1234567890123456",
                "+55 86 99539-2456",
                "+55abc95392456"
        })
        void invalidFormatIsRejectedWithoutQuerying(String phone) {
            Result<UserEntity> result = service.execute(new FindUserByPhoneCommand(phone));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("phone", List.of(FORMAT_MESSAGE));
            verifyNoInteractions(userRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(userRepository.findByPhone(PHONE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindUserByPhoneCommand(PHONE))).isSameAs(timeout);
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
            Method execute = FindUserByPhoneService.class.getMethod("execute", FindUserByPhoneCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}