package br.com.anderson.chat.modules.identity.application.services.rolepermission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.rolepermission.FindRolePermissionByIdCommand;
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
class FindRolePermissionByIdServiceTest {

    private static final UUID LINK_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000d1");
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 16, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private RolePermissionRepository repository;

    private FindRolePermissionByIdService service;

    @BeforeEach
    void setUp() {
        service = new FindRolePermissionByIdService(repository);
    }

    private static RolePermissionEntity link() {
        return RolePermissionEntity.builder()
                .id(LINK_ID)
                .version(0)
                .createdAt(NOW)
                .updatedAt(NOW)
                .roleCode("MODERATOR")
                .permissionCode("report:read")
                .build();
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            RolePermissionEntity link = link();
            when(repository.findById(LINK_ID)).thenReturn(Optional.of(link));

            Result<RolePermissionEntity> result = service.execute(new FindRolePermissionByIdCommand(LINK_ID));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(link);
            assertThat(result.requireData().isActive()).isTrue();
        }

        @Test
        void queriesOnceAndNeverLooksUpRevokedLinks() {
            when(repository.findById(LINK_ID)).thenReturn(Optional.of(link()));

            service.execute(new FindRolePermissionByIdCommand(LINK_ID));

            verify(repository, times(1)).findById(LINK_ID);
            verify(repository, never()).findByIdWithDeleted(any());
            verifyNoMoreInteractions(repository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheRepositoryIsEmpty() {
            when(repository.findById(LINK_ID)).thenReturn(Optional.empty());

            Result<RolePermissionEntity> result = service.execute(new FindRolePermissionByIdCommand(LINK_ID));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Role permission not found");
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(repository.findById(LINK_ID)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindRolePermissionByIdCommand(LINK_ID))).isSameAs(timeout);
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
            Method execute = FindRolePermissionByIdService.class.getMethod("execute", FindRolePermissionByIdCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}