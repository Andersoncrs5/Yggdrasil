package br.com.anderson.chat.modules.identity.application.services.userrole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindRolesOfUserCommand;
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
import java.util.List;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindRolesOfUserServiceTest {

    private static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 16, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private UserRoleRepository repository;

    private FindRolesOfUserService service;

    @BeforeEach
    void setUp() {
        service = new FindRolesOfUserService(repository);
    }

    private static UserRoleEntity link(String roleCode) {
        return UserRoleEntity.builder()
                .id(UUID.randomUUID())
                .version(0)
                .createdAt(NOW)
                .updatedAt(NOW)
                .userId(USER_ID)
                .roleCode(roleCode)
                .grantedAt(NOW)
                .build();
    }

    @Nested
    class Success {

        @Test
        void returnsTheActiveLinksInTheRepositoryOrder() {
            List<UserRoleEntity> links = List.of(link("USER"), link("MODERATOR"));
            when(repository.findAllActiveByUserId(USER_ID)).thenReturn(links);

            Result<List<UserRoleEntity>> result = service.execute(new FindRolesOfUserCommand(USER_ID));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData())
                    .extracting(UserRoleEntity::getRoleCode)
                    .containsExactly("USER", "MODERATOR");
        }

        @Test
        void returnsAnEmptyListWhenTheUserHasNoRoles() {
            when(repository.findAllActiveByUserId(USER_ID)).thenReturn(List.of());

            Result<List<UserRoleEntity>> result = service.execute(new FindRolesOfUserCommand(USER_ID));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isEmpty();
        }

        @Test
        void queriesTheExactUserOnlyOnce() {
            when(repository.findAllActiveByUserId(USER_ID)).thenReturn(List.of());

            service.execute(new FindRolesOfUserCommand(USER_ID));

            verify(repository, times(1)).findAllActiveByUserId(USER_ID);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(repository.findAllActiveByUserId(USER_ID)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindRolesOfUserCommand(USER_ID))).isSameAs(timeout);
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
            Method execute = FindRolesOfUserService.class.getMethod("execute", FindRolesOfUserCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}