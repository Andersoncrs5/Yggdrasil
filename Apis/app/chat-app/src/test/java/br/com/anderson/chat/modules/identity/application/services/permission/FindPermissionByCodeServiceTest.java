package br.com.anderson.chat.modules.identity.application.services.permission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.permission.FindPermissionByCodeCommand;
import br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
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
class FindPermissionByCodeServiceTest {

    private static final String CODE = "report:read";
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 15, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private PermissionRepository permissionRepository;

    private FindPermissionByCodeService service;

    @BeforeEach
    void setUp() {
        service = new FindPermissionByCodeService(permissionRepository);
    }

    private static PermissionEntity permission() {
        return PermissionEntity.create(UUID.randomUUID(), CODE,
                new PermissionEntity.Details("Read reports", null, 0, null), ADMIN_ID, NOW).requireData();
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            PermissionEntity permission = permission();
            when(permissionRepository.findByCode(CODE)).thenReturn(Optional.of(permission));

            Result<PermissionEntity> result = service.execute(new FindPermissionByCodeCommand(CODE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(permission);
        }

        @Test
        void inactivePermissionIsStillFound() {
            PermissionEntity inactive = permission();
            assertThat(inactive.deactivate(NOW).isSuccess()).isTrue();
            when(permissionRepository.findByCode(CODE)).thenReturn(Optional.of(inactive));

            Result<PermissionEntity> result = service.execute(new FindPermissionByCodeCommand(CODE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().isActive()).isFalse();
        }

        @Test
        void normalizesCaseAndSurroundingSpaces() {
            when(permissionRepository.findByCode(CODE)).thenReturn(Optional.of(permission()));

            Result<PermissionEntity> result = service.execute(new FindPermissionByCodeCommand("  Report:READ  "));

            assertThat(result.isSuccess()).isTrue();
            verify(permissionRepository).findByCode(CODE);
            verifyNoMoreInteractions(permissionRepository);
        }

        @Test
        void queriesOnceAndNeverLooksUpDeletedPermissions() {
            when(permissionRepository.findByCode(CODE)).thenReturn(Optional.of(permission()));

            service.execute(new FindPermissionByCodeCommand(CODE));

            verify(permissionRepository, times(1)).findByCode(CODE);
            verify(permissionRepository, never()).findByCodeWithDeleted(any());
            verifyNoMoreInteractions(permissionRepository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheRepositoryIsEmpty() {
            when(permissionRepository.findByCode(CODE)).thenReturn(Optional.empty());

            Result<PermissionEntity> result = service.execute(new FindPermissionByCodeCommand(CODE));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Permission not found");
            verify(permissionRepository, times(1)).findByCode(CODE);
            verifyNoMoreInteractions(permissionRepository);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "   ", "\t"})
        void missingCodeIsRejectedWithoutQuerying(String code) {
            Result<PermissionEntity> result = service.execute(new FindPermissionByCodeCommand(code));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("code", List.of("is required"));
            verifyNoInteractions(permissionRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"report", "report:", ":read", "report read"})
        void invalidFormatIsRejectedWithoutQuerying(String code) {
            Result<PermissionEntity> result = service.execute(new FindPermissionByCodeCommand(code));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors())
                    .containsEntry("code", List.of(PermissionValidationRules.CODE_MESSAGE));
            verifyNoInteractions(permissionRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(permissionRepository.findByCode(CODE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindPermissionByCodeCommand(CODE))).isSameAs(timeout);
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingTheRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(permissionRepository);
        }

        @Test
        void executeIsNotTransactional() throws NoSuchMethodException {
            Method execute = FindPermissionByCodeService.class.getMethod("execute", FindPermissionByCodeCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}