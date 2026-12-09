package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.ExistsUserByPhoneCommand;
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
class ExistsUserByPhoneServiceTest {

    private static final String PHONE = "+5586995392456";
    private static final String FORMAT_MESSAGE = "must be in E.164 format, e.g. +5586999999999";

    @Mock
    private UserRepository userRepository;

    private ExistsUserByPhoneService service;

    @BeforeEach
    void setUp() {
        service = new ExistsUserByPhoneService(userRepository);
    }

    @Nested
    class Lookup {

        @Test
        void returnsTrueWhenThePhoneIsTaken() {
            when(userRepository.existsByPhone(PHONE)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsUserByPhoneCommand(PHONE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isTrue();
        }

        @Test
        void returnsFalseWhenThePhoneIsFree() {
            when(userRepository.existsByPhone(PHONE)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsUserByPhoneCommand(PHONE));

            assertThat(result.requireData()).isFalse();
        }

        @Test
        void queriesTheRepositoryExactlyOnce() {
            when(userRepository.existsByPhone(PHONE)).thenReturn(false);

            service.execute(new ExistsUserByPhoneCommand(PHONE));

            verify(userRepository, times(1)).existsByPhone(PHONE);
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void stripsSurroundingSpaces() {
            when(userRepository.existsByPhone(PHONE)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsUserByPhoneCommand("  " + PHONE + "  "));

            assertThat(result.requireData()).isTrue();
            verify(userRepository).existsByPhone(PHONE);
            verifyNoMoreInteractions(userRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"+12345678", "+123456789012345"})
        void acceptsBoundaryLengths(String phone) {
            when(userRepository.existsByPhone(phone)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsUserByPhoneCommand(phone));

            assertThat(result.isSuccess()).isTrue();
            verify(userRepository).existsByPhone(phone);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "   ", "\t"})
        void missingPhoneIsRejectedWithoutQuerying(String phone) {
            Result<Boolean> result = service.execute(new ExistsUserByPhoneCommand(phone));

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
                "+55(86)995392456",
                "+55abc95392456"
        })
        void invalidFormatIsRejectedWithoutQuerying(String phone) {
            Result<Boolean> result = service.execute(new ExistsUserByPhoneCommand(phone));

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
            when(userRepository.existsByPhone(PHONE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new ExistsUserByPhoneCommand(PHONE))).isSameAs(timeout);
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
            Method execute = ExistsUserByPhoneService.class.getMethod("execute", ExistsUserByPhoneCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}