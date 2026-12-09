package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.CreateUserCommand;
import br.com.anderson.chat.modules.identity.application.dto.user.request.CreateUserDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class CreateUserServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-04T16:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);

    private static final String PHONE = "+5586995392456";
    private static final String EMAIL = "anderson@example.com";
    private static final String DISPLAY_NAME = "Anderson";

    @Mock
    private UserRepository userRepository;

    private Clock clock;

    private CreateUserService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new CreateUserService(userRepository, clock);
    }

    private static CreateUserCommand command(String phone, String email, String displayName) {
        return new CreateUserCommand(new CreateUserDTO(phone, email, displayName));
    }

    private static CreateUserCommand validCommand() {
        return command(PHONE, EMAIL, DISPLAY_NAME);
    }

    private void repositoryReturnsWhatItReceives() {
        when(userRepository.insert(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class Success {

        @Test
        void returnsCreatedWithThePersistedUser() {
            repositoryReturnsWhatItReceives();

            Result<UserEntity> result = service.execute(validCommand());

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.isFailure()).isFalse();
            assertThat(result.getStatus()).isEqualTo(201);
            assertThat(result.getErrors()).isEmpty();
            assertThat(result.requireData()).isNotNull();
        }

        @Test
        void insertsAUserBuiltFromTheCommand() {
            repositoryReturnsWhatItReceives();
            ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);

            service.execute(validCommand());

            verify(userRepository, times(1)).insert(captor.capture());
            UserEntity inserted = captor.getValue();
            assertThat(inserted.getId()).isNotNull();
            assertThat(inserted.getPhone()).isEqualTo(PHONE);
            assertThat(inserted.getEmail()).isEqualTo(EMAIL);
            assertThat(inserted.getDisplayName()).isEqualTo(DISPLAY_NAME);
            assertThat(inserted.getVersion()).isZero();
            assertThat(inserted.isDeleted()).isFalse();
            assertThat(inserted.getDeletedAt()).isNull();
        }

        @Test
        void usesTheInjectedClockForTimestamps() {
            repositoryReturnsWhatItReceives();
            ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);

            service.execute(validCommand());

            verify(userRepository).insert(captor.capture());
            assertThat(captor.getValue().getCreatedAt()).isEqualTo(NOW);
            assertThat(captor.getValue().getUpdatedAt()).isEqualTo(NOW);
        }

        @Test
        void returnsTheInstanceGivenBackByTheRepository() {
            UserEntity persisted = new CreateUserService(userRepository, Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC))
                    .getClass() == CreateUserService.class
                    ? UserEntity.register(java.util.UUID.randomUUID(), PHONE, EMAIL, DISPLAY_NAME, NOW).requireData()
                    : null;
            when(userRepository.insert(any(UserEntity.class))).thenReturn(persisted);

            Result<UserEntity> result = service.execute(validCommand());

            assertThat(result.requireData()).isSameAs(persisted);
        }

        @Test
        void generatesANewIdOnEveryExecution() {
            repositoryReturnsWhatItReceives();
            ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);

            service.execute(validCommand());
            service.execute(command("+5586995392457", "other@example.com", "Other"));

            verify(userRepository, times(2)).insert(captor.capture());
            List<UserEntity> inserted = captor.getAllValues();
            assertThat(inserted).hasSize(2);
            assertThat(inserted.get(0).getId()).isNotEqualTo(inserted.get(1).getId());
        }

        @Test
        void readsTheClockBeforePersistingAndDoesNothingElse() {
            repositoryReturnsWhatItReceives();

            service.execute(validCommand());

            InOrder order = inOrder(clock, userRepository);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(userRepository).insert(any(UserEntity.class));
            order.verifyNoMoreInteractions();
            verifyNoMoreInteractions(userRepository);
        }
    }

    @Nested
    class DomainFailure {

        @Test
        void blankDisplayNameFailsWithoutTouchingTheRepository() {
            Result<UserEntity> result = service.execute(command(PHONE, EMAIL, "   "));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getStatus()).isGreaterThanOrEqualTo(400).isLessThan(500);
            assertThat(result.getFirstError()).isNotBlank();
            verifyNoInteractions(userRepository);
        }

        @Test
        void missingPhoneAndEmailFailsWithoutTouchingTheRepository() {
            Result<UserEntity> result = service.execute(command(null, null, DISPLAY_NAME));

            assertThat(result.isFailure()).isTrue();
            verify(userRepository, never()).insert(any());
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void domainFailureIsPropagatedWithItsStatus() {
            Result<UserEntity> direct = UserEntity.register(
                    java.util.UUID.randomUUID(), PHONE, EMAIL, "   ", NOW);

            Result<UserEntity> result = service.execute(command(PHONE, EMAIL, "   "));

            assertThat(result.getStatus()).isEqualTo(direct.getStatus());
            assertThat(result.getErrors()).isEqualTo(direct.getErrors());
            assertThat(result.getValidationErrors()).isEqualTo(direct.getValidationErrors());
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void uniqueViolationPropagatesUnchanged() {
            DataIntegrityViolationException violation = new DataIntegrityViolationException("uq_users_email");
            when(userRepository.insert(any(UserEntity.class))).thenThrow(violation);

            assertThatThrownBy(() -> service.execute(validCommand())).isSameAs(violation);

            verify(userRepository, times(1)).insert(any(UserEntity.class));
            verifyNoMoreInteractions(userRepository);
        }

        @Test
        void otherDataAccessErrorsPropagateUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(userRepository.insert(any(UserEntity.class))).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(validCommand()))
                    .isSameAs(timeout)
                    .isNotInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void unexpectedRuntimeExceptionsAreNotWrapped() {
            IllegalStateException boom = new IllegalStateException("boom");
            when(userRepository.insert(any(UserEntity.class))).thenThrow(boom);

            assertThatThrownBy(() -> service.execute(validCommand()))
                    .isExactlyInstanceOf(IllegalStateException.class)
                    .isSameAs(boom)
                    .hasNoCause();
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejected() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);
            verifyNoInteractions(userRepository);
        }

        @Test
        void executeIsTransactional() throws NoSuchMethodException {
            Method execute = CreateUserService.class.getMethod("execute", CreateUserCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            ResultTransaction annotation = execute.getAnnotation(ResultTransaction.class);
            assertThat(annotation.readOnly()).isFalse();
        }
    }
}