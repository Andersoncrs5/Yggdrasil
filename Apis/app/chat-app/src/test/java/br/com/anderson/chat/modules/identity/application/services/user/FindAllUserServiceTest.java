package br.com.anderson.chat.modules.identity.application.services.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.user.FindAllUserCommand;
import br.com.anderson.chat.modules.identity.application.dto.user.filter.UserFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.UserEntity;
import br.com.anderson.chat.modules.identity.domain.enums.UserStatusEnum;
import br.com.anderson.chat.modules.identity.port.out.repositories.UserRepository;
import br.com.anderson.chat.shared.bases.filter.enums.StringMatchModeEnum;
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
class FindAllUserServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 4, 16, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private UserRepository repository;

    private FindAllUserService service;

    @BeforeEach
    void setUp() {
        service = new FindAllUserService(repository);
    }

    private static UserEntity user(String displayName) {
        return UserEntity.register(UUID.randomUUID(), null, displayName.toLowerCase() + "@example.com", displayName, NOW)
                .requireData();
    }

    private static UserFilterDTO filter() {
        return UserFilterDTO.builder()
                .displayName("ander")
                .displayNameMatch(StringMatchModeEnum.CONTAINS)
                .statuses(Set.of(UserStatusEnum.ACTIVE))
                .build();
    }

    @Nested
    class Success {

        @Test
        void returnsTheExactResultFromTheRepository() {
            UserFilterDTO filter = filter();
            Page<UserEntity> page = Page.of(List.of(user("Anderson"), user("Andressa")), 2, 0, 20);
            Result<Page<UserEntity>> expected = Result.ok(page);
            when(repository.search(filter)).thenReturn(expected);

            Result<Page<UserEntity>> result = service.execute(new FindAllUserCommand(filter));

            assertThat(result).isSameAs(expected);
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().content()).hasSize(2);
            assertThat(result.requireData().content())
                    .extracting(UserEntity::getDisplayName)
                    .containsExactly("Anderson", "Andressa");
        }

        @Test
        void passesTheSameFilterInstanceToTheRepository() {
            UserFilterDTO filter = filter();
            when(repository.search(filter)).thenReturn(Result.ok(Page.empty(0, 20)));

            service.execute(new FindAllUserCommand(filter));

            ArgumentCaptor<UserFilterDTO> captor = ArgumentCaptor.forClass(UserFilterDTO.class);
            verify(repository, times(1)).search(captor.capture());
            assertThat(captor.getValue()).isSameAs(filter);
            assertThat(captor.getValue().getDisplayName()).isEqualTo("ander");
            assertThat(captor.getValue().getDisplayNameMatch()).isEqualTo(StringMatchModeEnum.CONTAINS);
            assertThat(captor.getValue().getStatuses()).containsExactly(UserStatusEnum.ACTIVE);
        }

        @Test
        void callsOnlySearchAndNothingElse() {
            UserFilterDTO filter = filter();
            when(repository.search(same(filter))).thenReturn(Result.ok(Page.empty(0, 20)));

            service.execute(new FindAllUserCommand(filter));

            verify(repository).search(same(filter));
            verifyNoMoreInteractions(repository);
        }

        @Test
        void returnsAnEmptyPageAsSuccess() {
            UserFilterDTO filter = filter();
            when(repository.search(filter)).thenReturn(Result.ok(Page.empty(0, 20)));

            Result<Page<UserEntity>> result = service.execute(new FindAllUserCommand(filter));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().hasContent()).isFalse();
            assertThat(result.requireData().content()).isEmpty();
            assertThat(result.requireData().hasNext()).isFalse();
        }

        @Test
        void keepsPaginationMetadataUntouched() {
            UserFilterDTO filter = filter();
            Page<UserEntity> page = Page.of(List.of(user("Anderson")), 41, 2, 20);
            when(repository.search(filter)).thenReturn(Result.ok(page));

            Page<UserEntity> returned = service.execute(new FindAllUserCommand(filter)).requireData();

            assertThat(returned).isSameAs(page);
            assertThat(returned.page()).isEqualTo(page.page());
            assertThat(returned.hasPrevious()).isTrue();
            assertThat(returned.hasNext()).isFalse();
        }

        @Test
        void worksWithADefaultFilter() {
            UserFilterDTO filter = new UserFilterDTO();
            when(repository.search(filter)).thenReturn(Result.ok(Page.empty(0, 20)));

            Result<Page<UserEntity>> result = service.execute(new FindAllUserCommand(filter));

            assertThat(result.isSuccess()).isTrue();
            verify(repository).search(same(filter));
        }
    }

    @Nested
    class Failure {

        @Test
        void propagatesAFailureResultFromTheRepository() {
            UserFilterDTO filter = filter();
            Result<Page<UserEntity>> failure = Result.badRequest("Invalid sort field: password");
            when(repository.search(filter)).thenReturn(failure);

            Result<Page<UserEntity>> result = service.execute(new FindAllUserCommand(filter));

            assertThat(result).isSameAs(failure);
            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getFirstError()).isEqualTo("Invalid sort field: password");
        }

        @Test
        void exceptionFromTheRepositoryPropagatesUnchanged() {
            UserFilterDTO filter = filter();
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(repository.search(filter)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindAllUserCommand(filter)))
                    .isSameAs(timeout)
                    .hasNoCause();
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
            Method execute = FindAllUserService.class.getMethod("execute", FindAllUserCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}