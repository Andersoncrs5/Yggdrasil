package br.com.anderson.chat.modules.identity.application.services.permission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.permission.FindAllPermissionCommand;
import br.com.anderson.chat.modules.identity.application.dto.permission.filter.PermissionFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.page.Page;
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
class FindAllPermissionServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 15, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private PermissionRepository permissionRepository;

    private FindAllPermissionService service;

    @BeforeEach
    void setUp() {
        service = new FindAllPermissionService(permissionRepository);
    }

    private static PermissionEntity permission(String code, String name) {
        return PermissionEntity.create(UUID.randomUUID(), code,
                new PermissionEntity.Details(name, null, 0, null), ADMIN_ID, NOW).requireData();
    }

    @Nested
    class Success {

        @Test
        void returnsTheExactResultFromTheRepository() {
            PermissionFilterDTO filter = PermissionFilterDTO.builder().build();
            Page<PermissionEntity> page = Page.of(
                    List.of(permission("report:read", "Read reports"), permission("report:write", "Write reports")), 2, 0, 20);
            Result<Page<PermissionEntity>> expected = Result.ok(page);
            when(permissionRepository.search(filter)).thenReturn(expected);

            Result<Page<PermissionEntity>> result = service.execute(new FindAllPermissionCommand(filter));

            assertThat(result).isSameAs(expected);
            assertThat(result.requireData().content())
                    .extracting(PermissionEntity::getCode)
                    .containsExactly("report:read", "report:write");
        }

        @Test
        void passesTheSameFilterInstanceAndCallsOnlySearch() {
            PermissionFilterDTO filter = PermissionFilterDTO.builder().build();
            when(permissionRepository.search(same(filter))).thenReturn(Result.ok(Page.empty(0, 20)));

            service.execute(new FindAllPermissionCommand(filter));

            verify(permissionRepository, times(1)).search(same(filter));
            verifyNoMoreInteractions(permissionRepository);
        }

        @Test
        void returnsAnEmptyPageAsSuccess() {
            PermissionFilterDTO filter = PermissionFilterDTO.builder().build();
            when(permissionRepository.search(filter)).thenReturn(Result.ok(Page.empty(0, 20)));

            Result<Page<PermissionEntity>> result = service.execute(new FindAllPermissionCommand(filter));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().content()).isEmpty();
        }

        @Test
        void keepsPaginationMetadataUntouched() {
            PermissionFilterDTO filter = PermissionFilterDTO.builder().build();
            Page<PermissionEntity> page = Page.of(List.of(permission("report:read", "Read reports")), 41, 2, 20);
            when(permissionRepository.search(filter)).thenReturn(Result.ok(page));

            Page<PermissionEntity> returned = service.execute(new FindAllPermissionCommand(filter)).requireData();

            assertThat(returned).isSameAs(page);
            assertThat(returned.page()).isEqualTo(page.page());
        }
    }

    @Nested
    class Failure {

        @Test
        void propagatesAFailureResultFromTheRepository() {
            PermissionFilterDTO filter = PermissionFilterDTO.builder().build();
            Result<Page<PermissionEntity>> failure = Result.badRequest("Invalid sort field: secret");
            when(permissionRepository.search(filter)).thenReturn(failure);

            Result<Page<PermissionEntity>> result = service.execute(new FindAllPermissionCommand(filter));

            assertThat(result).isSameAs(failure);
            assertThat(result.getStatus()).isEqualTo(400);
        }

        @Test
        void exceptionFromTheRepositoryPropagatesUnchanged() {
            PermissionFilterDTO filter = PermissionFilterDTO.builder().build();
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(permissionRepository.search(filter)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindAllPermissionCommand(filter))).isSameAs(timeout);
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
            Method execute = FindAllPermissionService.class.getMethod("execute", FindAllPermissionCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}