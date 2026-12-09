package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.FindRolePermissionByCodesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.RolePermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RolePermissionRepository;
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
class FindRolePermissionByCodesServiceTest {

    private static final String ROLE = "MODERATOR";
    private static final String PERMISSION = "report:read";
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 16, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private RolePermissionRepository repository;

    private FindRolePermissionByCodesService service;

    @BeforeEach
    void setUp() {
        service = new FindRolePermissionByCodesService(repository);
    }

    private static RolePermissionEntity link() {
        return RolePermissionEntity.builder()
                .id(UUID.randomUUID())
                .version(0)
                .createdAt(NOW)
                .updatedAt(NOW)
                .roleCode(ROLE)
                .permissionCode(PERMISSION)
                .build();
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            RolePermissionEntity link = link();
            when(repository.findActive(ROLE, PERMISSION)).thenReturn(Optional.of(link));

            Result<RolePermissionEntity> result = service.execute(new FindRolePermissionByCodesCommand(ROLE, PERMISSION));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(link);
        }

        @Test
        void queriesWithNormalizedCodesExactlyOnce() {
            when(repository.findActive(ROLE, PERMISSION)).thenReturn(Optional.of(link()));

            service.execute(new FindRolePermissionByCodesCommand("  moderator ", " REPORT:Read "));

            verify(repository, times(1)).findActive(ROLE, PERMISSION);
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenThereIsNoActiveLink() {
            when(repository.findActive(ROLE, PERMISSION)).thenReturn(Optional.empty());

            Result<RolePermissionEntity> result = service.execute(new FindRolePermissionByCodesCommand(ROLE, PERMISSION));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Role permission not found");
        }
    }

    @Nested
    class InvalidInput {

        @Test
        void invalidCodesAreRejectedWithoutQuerying() {
            Result<RolePermissionEntity> result = service.execute(new FindRolePermissionByCodesCommand("1ADMIN", "report"));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsOnlyKeys("roleCode", "permissionCode");
            verifyNoInteractions(repository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(repository.findActive(ROLE, PERMISSION)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindRolePermissionByCodesCommand(ROLE, PERMISSION)))
                    .isSameAs(timeout);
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
            Method execute = FindRolePermissionByCodesService.class
                    .getMethod("execute", FindRolePermissionByCodesCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}