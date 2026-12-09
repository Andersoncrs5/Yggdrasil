package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.FindUserByWebauthnUserHandleCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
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
class FindUserByWebauthnUserHandleServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 4, 16, 0, 0, 0, ZoneOffset.UTC);
    private static final String SIZE_MESSAGE =
            "must have between 1 and " + UserEntity.WEBAUTHN_USER_HANDLE_MAX_BYTES + " bytes";

    @Mock
    private UserRepository userRepository;

    private FindUserByWebauthnUserHandleService service;

    @BeforeEach
    void setUp() {
        service = new FindUserByWebauthnUserHandleService(userRepository);
    }

    private static byte[] handle(int size) {
        byte[] bytes = new byte[size];
        for (int i = 0; i < size; i++) {
            bytes[i] = (byte) (i + 1);
        }
        return bytes;
    }

    private static UserEntity user(byte[] handle) {
        UserEntity user = UserEntity.register(UUID.randomUUID(), "+5586995392456", null, "Anderson", NOW).requireData();
        assertThat(user.assignWebauthnUserHandle(handle, NOW).isSuccess()).isTrue();
        return user;
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            byte[] handle = handle(32);
            UserEntity user = user(handle);
            when(userRepository.findByWebauthnUserHandle(aryEq(handle))).thenReturn(Optional.of(user));

            Result<UserEntity> result = service.execute(new FindUserByWebauthnUserHandleCommand(handle));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(user);
        }

        @Test
        void queriesTheRepositoryExactlyOnceWithTheSameBytes() {
            byte[] handle = handle(32);
            when(userRepository.findByWebauthnUserHandle(aryEq(handle))).thenReturn(Optional.of(user(handle)));

            service.execute(new FindUserByWebauthnUserHandleCommand(handle));

            verify(userRepository, times(1)).findByWebauthnUserHandle(aryEq(handle));
            verifyNoMoreInteractions(userRepository);
        }

        @ParameterizedTest
        @ValueSource(ints = {1, UserEntity.WEBAUTHN_USER_HANDLE_MAX_BYTES})
        void acceptsBoundarySizes(int size) {
            byte[] handle = handle(size);
            when(userRepository.findByWebauthnUserHandle(aryEq(handle))).thenReturn(Optional.empty());

            Result<UserEntity> result = service.execute(new FindUserByWebauthnUserHandleCommand(handle));

            assertThat(result.getStatus()).isEqualTo(404);
            verify(userRepository).findByWebauthnUserHandle(aryEq(handle));
        }

        @Test
        void mutatingTheOriginalArrayAfterBuildingTheCommandDoesNotChangeTheLookup() {
            byte[] original = handle(32);
            byte[] expected = original.clone();
            FindUserByWebauthnUserHandleCommand command = new FindUserByWebauthnUserHandleCommand(original);
            original[0] = 99;
            when(userRepository.findByWebauthnUserHandle(aryEq(expected))).thenReturn(Optional.of(user(expected)));

            Result<UserEntity> result = service.execute(command);

            assertThat(result.isSuccess()).isTrue();
            verify(userRepository).findByWebauthnUserHandle(aryEq(expected));
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheRepositoryIsEmpty() {
            byte[] handle = handle(32);
            when(userRepository.findByWebauthnUserHandle(aryEq(handle))).thenReturn(Optional.empty());

            Result<UserEntity> result = service.execute(new FindUserByWebauthnUserHandleCommand(handle));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("User not found");
            verify(userRepository, times(1)).findByWebauthnUserHandle(aryEq(handle));
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @ValueSource(ints = {0, UserEntity.WEBAUTHN_USER_HANDLE_MAX_BYTES + 1, 128})
        void invalidSizeIsRejectedWithoutQuerying(int size) {
            Result<UserEntity> result = service.execute(new FindUserByWebauthnUserHandleCommand(handle(size)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("userHandle", List.of(SIZE_MESSAGE));
            verifyNoInteractions(userRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            byte[] handle = handle(32);
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(userRepository.findByWebauthnUserHandle(aryEq(handle))).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindUserByWebauthnUserHandleCommand(handle))).isSameAs(timeout);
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
        void commandRejectsANullHandle() {
            assertThatThrownBy(() -> new FindUserByWebauthnUserHandleCommand(null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        void commandAccessorReturnsACopy() {
            FindUserByWebauthnUserHandleCommand command = new FindUserByWebauthnUserHandleCommand(handle(8));

            byte[] first = command.userHandle();
            first[0] = 99;

            assertThat(command.userHandle()).isNotSameAs(first).startsWith((byte) 1);
        }

        @Test
        void executeIsNotTransactional() throws NoSuchMethodException {
            Method execute = FindUserByWebauthnUserHandleService.class
                    .getMethod("execute", FindUserByWebauthnUserHandleCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}