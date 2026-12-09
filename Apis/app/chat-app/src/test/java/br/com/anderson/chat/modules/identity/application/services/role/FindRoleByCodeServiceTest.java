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

import br.com.anderson.chat.modules.identity.application.commands.roles.FindRoleByCodeCommand;
import br.com.anderson.chat.modules.identity.application.services.roles.FindRoleByCodeService;
import br.com.anderson.chat.modules.identity.domain.entity.RoleEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.RoleRepository;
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
class FindRoleByCodeServiceTest {

    private static final String CODE = "MODERATOR";
    private static final String FORMAT_MESSAGE =
            "must have 2 to 32 characters: uppercase letters or underscore, starting with a letter";
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 7, 13, 0, 0, 0, ZoneOffset.UTC);
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private RoleRepository roleRepository;

    private FindRoleByCodeService service;

    @BeforeEach
    void setUp() {
        service = new FindRoleByCodeService(roleRepository);
    }

    private static RoleEntity role() {
        return RoleEntity.create(
                UUID.randomUUID(),
                CODE,
                new RoleEntity.Details("Moderator", "Moderates reports", 10, "shield", "blue"),
                ADMIN_ID,
                NOW).requireData();
    }

    @Nested
    class Found {

        @Test
        void returnsOkWithTheInstanceFromTheRepository() {
            RoleEntity role = role();
            when(roleRepository.findByCode(CODE)).thenReturn(Optional.of(role));

            Result<RoleEntity> result = service.execute(new FindRoleByCodeCommand(CODE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isSameAs(role);
        }

        @Test
        void inactiveRoleIsStillFound() {
            RoleEntity inactive = role();
            assertThat(inactive.deactivate(NOW).isSuccess()).isTrue();
            when(roleRepository.findByCode(CODE)).thenReturn(Optional.of(inactive));

            Result<RoleEntity> result = service.execute(new FindRoleByCodeCommand(CODE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData().isActive()).isFalse();
        }

        @Test
        void normalizesCaseAndSurroundingSpaces() {
            when(roleRepository.findByCode(CODE)).thenReturn(Optional.of(role()));

            Result<RoleEntity> result = service.execute(new FindRoleByCodeCommand("  moderator  "));

            assertThat(result.isSuccess()).isTrue();
            verify(roleRepository).findByCode(CODE);
            verifyNoMoreInteractions(roleRepository);
        }

        @Test
        void queriesTheRepositoryExactlyOnceAndNeverLooksUpDeletedRoles() {
            when(roleRepository.findByCode(CODE)).thenReturn(Optional.of(role()));

            service.execute(new FindRoleByCodeCommand(CODE));

            verify(roleRepository, times(1)).findByCode(CODE);
            verify(roleRepository, never()).findByCodeWithDeleted(any());
            verifyNoMoreInteractions(roleRepository);
        }
    }

    @Nested
    class NotFound {

        @Test
        void returnsNotFoundWhenTheRepositoryIsEmpty() {
            when(roleRepository.findByCode(CODE)).thenReturn(Optional.empty());

            Result<RoleEntity> result = service.execute(new FindRoleByCodeCommand(CODE));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getStatus()).isEqualTo(404);
            assertThat(result.getFirstError()).isEqualTo("Role not found");
            verify(roleRepository, times(1)).findByCode(CODE);
            verifyNoMoreInteractions(roleRepository);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "   ", "\t"})
        void missingCodeIsRejectedWithoutQuerying(String code) {
            Result<RoleEntity> result = service.execute(new FindRoleByCodeCommand(code));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("code", List.of("is required"));
            verifyNoInteractions(roleRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"A", "1ADMIN", "_ADMIN", "ADMIN ROLE", "ADMIN-ROLE", "ADMIN1", "ROLE_WITH_MORE_THAN_THIRTY_TWO_CH"})
        void invalidFormatIsRejectedWithoutQuerying(String code) {
            Result<RoleEntity> result = service.execute(new FindRoleByCodeCommand(code));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("code", List.of(FORMAT_MESSAGE));
            verifyNoInteractions(roleRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void exceptionPropagatesUnchanged() {
            QueryTimeoutException timeout = new QueryTimeoutException("timeout");
            when(roleRepository.findByCode(CODE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new FindRoleByCodeCommand(CODE))).isSameAs(timeout);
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
            Method execute = FindRoleByCodeService.class.getMethod("execute", FindRoleByCodeCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}