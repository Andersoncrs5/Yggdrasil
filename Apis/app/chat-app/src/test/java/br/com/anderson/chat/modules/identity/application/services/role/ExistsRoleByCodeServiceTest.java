package br.com.anderson.chat.modules.identity.application.services.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.roles.ExistsRoleByCodeCommand;
import br.com.anderson.chat.modules.identity.application.services.roles.ExistsRoleByCodeService;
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
import java.util.List;

@ExtendWith(MockitoExtension.class)
class ExistsRoleByCodeServiceTest {

    private static final String CODE = "MODERATOR";
    private static final String FORMAT_MESSAGE =
            "must have 2 to 32 characters: uppercase letters or underscore, starting with a letter";

    @Mock
    private RoleRepository roleRepository;

    private ExistsRoleByCodeService service;

    @BeforeEach
    void setUp() {
        service = new ExistsRoleByCodeService(roleRepository);
    }

    @Nested
    class Lookup {

        @Test
        void returnsTrueWhenTheCodeIsTaken() {
            when(roleRepository.existsByCode(CODE)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsRoleByCodeCommand(CODE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isTrue();
        }

        @Test
        void returnsFalseWhenTheCodeIsFree() {
            when(roleRepository.existsByCode(CODE)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsRoleByCodeCommand(CODE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.requireData()).isFalse();
        }

        @Test
        void queriesTheRepositoryExactlyOnce() {
            when(roleRepository.existsByCode(CODE)).thenReturn(false);

            service.execute(new ExistsRoleByCodeCommand(CODE));

            verify(roleRepository, times(1)).existsByCode(CODE);
            verifyNoMoreInteractions(roleRepository);
        }

        @Test
        void normalizesCaseAndSurroundingSpaces() {
            when(roleRepository.existsByCode(CODE)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsRoleByCodeCommand("  moderator  "));

            assertThat(result.requireData()).isTrue();
            verify(roleRepository).existsByCode(CODE);
            verifyNoMoreInteractions(roleRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"AB", "A_", "ROLE_ADMIN", "ABCDEFGHIJKLMNOPQRSTUVWXYZ_ABCDE"})
        void acceptsBoundaryCodes(String code) {
            when(roleRepository.existsByCode(code)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsRoleByCodeCommand(code));

            assertThat(result.isSuccess()).isTrue();
            verify(roleRepository).existsByCode(code);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "   ", "\t"})
        void missingCodeIsRejectedWithoutQuerying(String code) {
            Result<Boolean> result = service.execute(new ExistsRoleByCodeCommand(code));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("code", List.of("is required"));
            verifyNoInteractions(roleRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"A", "1ADMIN", "_ADMIN", "ADMIN ROLE", "ADMIN-ROLE", "ADMIN1", "ROLE_WITH_MORE_THAN_THIRTY_TWO_CH"})
        void invalidFormatIsRejectedWithoutQuerying(String code) {
            Result<Boolean> result = service.execute(new ExistsRoleByCodeCommand(code));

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
            when(roleRepository.existsByCode(CODE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new ExistsRoleByCodeCommand(CODE))).isSameAs(timeout);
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
            Method execute = ExistsRoleByCodeService.class.getMethod("execute", ExistsRoleByCodeCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}