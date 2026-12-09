package br.com.anderson.chat.modules.identity.application.services.userrole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindUserRoleByCodesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindUserRoleByCodesServiceTest {

    private static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");
    private static final String ROLE = "MODERATOR";
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 16, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private UserRoleRepository repository;

    private FindUserRoleByCodesService service;

    @BeforeEach
    void setUp() {
        service = new FindUserRoleByCodesService(repository);
    }

    private static UserRoleEntity link() {
        return UserRoleEntity.builder()
                .id(UUID.randomUUID())
                .version(0)
                .createdAt(NOW)
                .updatedAt(NOW)
                .userId(USER_ID)
                .roleCode(ROLE)
                .grantedAt(NOW)
                .build();
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            UserRoleEntity link = link();
            when(repository.findActive(USER_ID, ROLE)).thenReturn(Optional.of(link));

            Result<UserRoleEntity> result = service.execute(new FindUserRoleByCodesCommand(USER_ID, ROLE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(link);
        }

        @Test
        void queriesWithTheExactUserAndNormalizedCodeOnlyOnce() {
            when(repository.findActive(USER_ID, ROLE)).thenReturn(Optional.of(link()));

            service.execute(new FindUserRoleByCodesCommand(USER_ID, "  moderator  "));

            verify(repository, times(1)).findActive(USER_ID, ROLE);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenThereIsNoActiveLink() {
            when(repository.findActive(USER_ID, ROLE)).thenReturn(Optional.empty());

            Result<UserRoleEntity> result = service.execute(new FindUserRoleByCodesCommand(USER_ID, ROLE));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("User role not found");
        }
    }

    @Nested
    class InvalidInput {

        @Test
        void invalidCodeIsRejectedWithoutQuerying() {
            Result<UserRoleEntity> result = service.execute(new FindUserRoleByCodesCommand(USER_ID, "1ADMIN"));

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
            when(repository.findActive(USER_ID, ROLE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindUserRoleByCodesCommand(USER_ID, ROLE))).isSameAs(timeout);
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
            Method execute = FindUserRoleByCodesService.class.getMethod("execute", FindUserRoleByCodesCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}