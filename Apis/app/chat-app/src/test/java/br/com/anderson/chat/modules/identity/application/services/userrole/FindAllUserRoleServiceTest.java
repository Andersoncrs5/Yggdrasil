package br.com.anderson.chat.modules.identity.application.services.userrole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.userrole.FindAllUserRoleCommand;
import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.UserRoleFilterDTO;
import br.com.anderson.chat.modules.identity.application.dto.userrole.filter.enums.UserRoleIncludeEnum;
import br.com.anderson.chat.modules.identity.domain.entity.UserRoleEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRoleRepository;
import br.com.anderson.chat.shared.page.Page;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindAllUserRoleServiceTest {

    private static final UUID USER_ID = UUID.fromString("0198f3a2-0000-7000-8000-000000000001");
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 8, 16, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private UserRoleRepository repository;

    private FindAllUserRoleService service;

    @BeforeEach
    void setUp() {
        service = new FindAllUserRoleService(repository);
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

    private static UserRoleFilterDTO filter() {
        return UserRoleFilterDTO.builder()
                .userId(USER_ID)
                .include(Set.of(UserRoleIncludeEnum.ROLE, UserRoleIncludeEnum.USER))
                .build();
    }

    @Nested
    class Success {

        @Test
        void returnsTheExactResultFromTheRepository() {
            UserRoleFilterDTO filter = filter();
            Page<UserRoleEntity> page = Page.of(List.of(link("MODERATOR"), link("SUPPORT")), 2, 0, 20);
            Result<Page<UserRoleEntity>> expected = Result.ok(page);
            when(repository.search(filter)).thenReturn(expected);

            Result<Page<UserRoleEntity>> result = service.execute(new FindAllUserRoleCommand(filter));

            assertThat(result).isSameAs(expected);
            assertThat(result.requireData().content())
                    .extracting(UserRoleEntity::getRoleCode)
                    .containsExactly("MODERATOR", "SUPPORT");
        }

        @Test
        void passesTheSameFilterInstanceWithItsIncludes() {
            UserRoleFilterDTO filter = filter();
            when(repository.search(filter)).thenReturn(Result.ok(Page.empty(0, 20)));

            service.execute(new FindAllUserRoleCommand(filter));

            ArgumentCaptor<UserRoleFilterDTO> captor = ArgumentCaptor.forClass(UserRoleFilterDTO.class);
            verify(repository, times(1)).search(captor.capture());
            assertThat(captor.getValue()).isSameAs(filter);
            assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
            assertThat(captor.getValue().includes(UserRoleIncludeEnum.ROLE)).isTrue();
            assertThat(captor.getValue().includes(UserRoleIncludeEnum.USER)).isTrue();
            assertThat(captor.getValue().includes(UserRoleIncludeEnum.GRANTED_BY)).isFalse();
        }

        @Test
        void callsOnlySearchAndNothingElse() {
            UserRoleFilterDTO filter = filter();
            when(repository.search(same(filter))).thenReturn(Result.ok(Page.empty(0, 20)));

            service.execute(new FindAllUserRoleCommand(filter));

            verify(repository).search(same(filter));
            verifyNoMoreInteractions(repository);
        }

        @Test
        void returnsAnEmptyPageAsSuccess() {
            UserRoleFilterDTO filter = filter();
            when(repository.search(filter)).thenReturn(Result.ok(Page.empty(0, 20)));

            Result<Page<UserRoleEntity>> result = service.execute(new FindAllUserRoleCommand(filter));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().content()).isEmpty();
        }
    }

    @Nested
    class Failure {

        @Test
        void propagatesAFailureResultFromTheRepository() {
            UserRoleFilterDTO filter = filter();
            Result<Page<UserRoleEntity>> failure = Result.badRequest("Invalid sort field: secret");
            when(repository.search(filter)).thenReturn(failure);

            Result<Page<UserRoleEntity>> result = service.execute(new FindAllUserRoleCommand(filter));

            assertThat(result).isSameAs(failure);
            assertThat(result.getStatus()).isEqualTo(400);
        }

        @Test
        void exceptionFromTheRepositoryPropagatesUnchanged() {
            UserRoleFilterDTO filter = filter();
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(repository.search(filter)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindAllUserRoleCommand(filter))).isSameAs(timeout);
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
            Method execute = FindAllUserRoleService.class.getMethod("execute", FindAllUserRoleCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}