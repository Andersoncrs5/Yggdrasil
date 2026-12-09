package br.com.anderson.chat.modules.identity.application.services.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.roles.FindAllRoleCommand;
import br.com.anderson.chat.modules.identity.application.dto.role.filter.RoleFilterDTO;
import br.com.anderson.chat.modules.identity.application.services.roles.FindAllRoleService;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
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
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindAllRoleServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 7, 13, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private RoleRepository roleRepository;

    private FindAllRoleService service;

    @BeforeEach
    void setUp() {
        service = new FindAllRoleService(roleRepository);
    }

    private static RoleEntity role(String code, String name, int displayOrder) {
        return RoleEntity.create(UUID.randomUUID(), code,
                new RoleEntity.Details(name, null, displayOrder, null, null), ADMIN_ID, NOW).requireData();
    }

    private static RoleFilterDTO filter() {
        return RoleFilterDTO.builder()
                .name("mod")
                .nameMatch(StringMatchModeEnum.CONTAINS)
                .active(true)
                .build();
    }

    @Nested
    class Success {

        @Test
        void returnsTheExactResultFromTheRepository() {
            RoleFilterDTO filter = filter();
            Page<RoleEntity> page = Page.of(List.of(role("MODERATOR", "Moderator", 1), role("MODERATOR_SENIOR", "Moderator Senior", 2)), 2, 0, 20);
            Result<Page<RoleEntity>> expected = Result.ok(page);
            when(roleRepository.search(filter)).thenReturn(expected);

            Result<Page<RoleEntity>> result = service.execute(new FindAllRoleCommand(filter));

            assertThat(result).isSameAs(expected);
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().content())
                    .extracting(RoleEntity::getCode)
                    .containsExactly("MODERATOR", "MODERATOR_SENIOR");
        }

        @Test
        void passesTheSameFilterInstanceToTheRepository() {
            RoleFilterDTO filter = filter();
            when(roleRepository.search(filter)).thenReturn(Result.ok(Page.empty(0, 20)));

            service.execute(new FindAllRoleCommand(filter));

            ArgumentCaptor<RoleFilterDTO> captor = ArgumentCaptor.forClass(RoleFilterDTO.class);
            verify(roleRepository, times(1)).search(captor.capture());
            assertThat(captor.getValue()).isSameAs(filter);
            assertThat(captor.getValue().getName()).isEqualTo("mod");
            assertThat(captor.getValue().getNameMatch()).isEqualTo(StringMatchModeEnum.CONTAINS);
            assertThat(captor.getValue().getActive()).isTrue();
        }

        @Test
        void callsOnlySearchAndNothingElse() {
            RoleFilterDTO filter = filter();
            when(roleRepository.search(same(filter))).thenReturn(Result.ok(Page.empty(0, 20)));

            service.execute(new FindAllRoleCommand(filter));

            verify(roleRepository).search(same(filter));
            verifyNoMoreInteractions(roleRepository);
        }

        @Test
        void returnsAnEmptyPageAsSuccess() {
            RoleFilterDTO filter = filter();
            when(roleRepository.search(filter)).thenReturn(Result.ok(Page.empty(0, 20)));

            Result<Page<RoleEntity>> result = service.execute(new FindAllRoleCommand(filter));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().hasContent()).isFalse();
            assertThat(result.requireData().content()).isEmpty();
        }

        @Test
        void keepsPaginationMetadataUntouched() {
            RoleFilterDTO filter = filter();
            Page<RoleEntity> page = Page.of(List.of(role("MODERATOR", "Moderator", 1)), 41, 2, 20);
            when(roleRepository.search(filter)).thenReturn(Result.ok(page));

            Page<RoleEntity> returned = service.execute(new FindAllRoleCommand(filter)).requireData();

            assertThat(returned).isSameAs(page);
            assertThat(returned.page()).isEqualTo(page.page());
        }
    }

    @Nested
    class Failure {

        @Test
        void propagatesAFailureResultFromTheRepository() {
            RoleFilterDTO filter = filter();
            Result<Page<RoleEntity>> failure = Result.badRequest("Invalid sort field: secret");
            when(roleRepository.search(filter)).thenReturn(failure);

            Result<Page<RoleEntity>> result = service.execute(new FindAllRoleCommand(filter));

            assertThat(result).isSameAs(failure);
            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(400);
            assertThat(result.getFirstError()).isEqualTo("Invalid sort field: secret");
        }

        @Test
        void exceptionFromTheRepositoryPropagatesUnchanged() {
            RoleFilterDTO filter = filter();
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(roleRepository.search(filter)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindAllRoleCommand(filter)))
                    .isSameAs(timeout)
                    .hasNoCause();
        }
    }

    @Nested
    class Contract {

        @Test
        void nullCommandIsRejectedWithoutTouchingTheRepository() {
            assertThatThrownBy(() -> service.execute(null)).isInstanceOf(NullPointerException.class);

            verifyNoInteractions(roleRepository);
        }

        @Test
        void executeIsNotTransactional() throws NoSuchMethodException {
            Method execute = FindAllRoleService.class.getMethod("execute", FindAllRoleCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}