package br.com.anderson.chat.modules.identity.application.services.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.roles.FindRoleByIdCommand;
import br.com.anderson.chat.modules.identity.application.services.roles.FindRoleByIdService;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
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
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class FindRoleByIdServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 4, 16, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID ROLE_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000r1".replace("r", "b"));
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private RoleRepository roleRepository;

    private FindRoleByIdService service;

    @BeforeEach
    void setUp() {
        service = new FindRoleByIdService(roleRepository);
    }

    private static RoleEntity role() {
        return RoleEntity.create(
                ROLE_ID,
                "MODERATOR",
                new RoleEntity.Details("Moderator", "Moderates reports", 10, "shield", "blue"),
                ADMIN_ID,
                NOW).requireData();
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            RoleEntity role = role();
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role));

            Result<RoleEntity> result = service.execute(new FindRoleByIdCommand(ROLE_ID));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.isFailure()).isFalse();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(role);
        }

        @Test
        void returnsTheRoleUnchanged() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));

            RoleEntity found = service.execute(new FindRoleByIdCommand(ROLE_ID)).requireData();

            assertThat(found.getId()).isEqualTo(ROLE_ID);
            assertThat(found.getCode()).isEqualTo("MODERATOR");
            assertThat(found.getName()).isEqualTo("Moderator");
            assertThat(found.getDescription()).isEqualTo("Moderates reports");
            assertThat(found.getDisplayOrder()).isEqualTo(10);
            assertThat(found.getIconKey()).isEqualTo("shield");
            assertThat(found.getColorKey()).isEqualTo("blue");
            assertThat(found.getCreatedBy()).isEqualTo(ADMIN_ID);
        }

        @Test
        void inactiveRoleIsStillFound() {
            RoleEntity inactive = role();
            assertThat(inactive.deactivate(NOW).isSuccess()).isTrue();
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(inactive));

            Result<RoleEntity> result = service.execute(new FindRoleByIdCommand(ROLE_ID));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().isActive()).isFalse();
            assertThat(result.requireData().isEffective()).isFalse();
        }

        @Test
        void passesTheExactIdAndQueriesOnlyOnce() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));
            ArgumentCaptor<UUID> captor = ArgumentCaptor.forClass(UUID.class);

            service.execute(new FindRoleByIdCommand(ROLE_ID));

            verify(roleRepository, times(1)).findById(captor.capture());
            assertThat(captor.getValue()).isEqualTo(ROLE_ID);
            verifyNoMoreInteractions(roleRepository);
        }

        @Test
        void neverLooksUpDeletedRoles() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.of(role()));

            service.execute(new FindRoleByIdCommand(ROLE_ID));

            verify(roleRepository, never()).findByIdWithDeleted(any());
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheRepositoryIsEmpty() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.empty());

            Result<RoleEntity> result = service.execute(new FindRoleByIdCommand(ROLE_ID));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Role not found");
        }

        @Test
        void doesNotFallBackToAnotherLookup() {
            when(roleRepository.findById(ROLE_ID)).thenReturn(Optional.empty());

            service.execute(new FindRoleByIdCommand(ROLE_ID));

            verify(roleRepository, times(1)).findById(ROLE_ID);
            verifyNoMoreInteractions(roleRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(roleRepository.findById(ROLE_ID)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindRoleByIdCommand(ROLE_ID)))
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
            Method execute = FindRoleByIdService.class.getMethod("execute", FindRoleByIdCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}