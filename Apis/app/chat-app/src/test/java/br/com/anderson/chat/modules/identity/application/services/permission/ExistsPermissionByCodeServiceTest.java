package br.com.anderson.chat.modules.identity.application.services.permission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.permission.ExistsPermissionByCodeCommand;
import br.com.anderson.chat.modules.identity.application.dto.permission.rules.PermissionValidationRules;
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
import java.util.List;

@ExtendWith(MockitoExtension.class)
class ExistsPermissionByCodeServiceTest {

    private static final String CODE = "report:read";

    @Mock
    private PermissionRepository permissionRepository;

    private ExistsPermissionByCodeService service;

    @BeforeEach
    void setUp() {
        service = new ExistsPermissionByCodeService(permissionRepository);
    }

    @Nested
    class Lookup {

        @Test
        void returnsTrueWhenTheCodeIsTaken() {
            when(permissionRepository.existsByCode(CODE)).thenReturn(true);

            Result<Boolean> result = service.execute(new ExistsPermissionByCodeCommand(CODE));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.requireData()).isTrue();
        }

        @Test
        void returnsFalseWhenTheCodeIsFree() {
            when(permissionRepository.existsByCode(CODE)).thenReturn(false);

            Result<Boolean> result = service.execute(new ExistsPermissionByCodeCommand(CODE));

            assertThat(result.requireData()).isFalse();
        }

        @Test
        void normalizesAndQueriesExactlyOnce() {
            when(permissionRepository.existsByCode(CODE)).thenReturn(true);

            service.execute(new ExistsPermissionByCodeCommand("  REPORT:Read  "));

            verify(permissionRepository, times(1)).existsByCode(CODE);
            verifyNoMoreInteractions(permissionRepository);
        }
    }

    @Nested
    class InvalidInput {

        @ParameterizedTest
        @EmptySource
        @ValueSource(strings = {" ", "   ", "\t"})
        void missingCodeIsRejectedWithoutQuerying(String code) {
            Result<Boolean> result = service.execute(new ExistsPermissionByCodeCommand(code));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsEntry("code", List.of("is required"));
            verifyNoInteractions(permissionRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"report", "report:", ":read", "report read"})
        void invalidFormatIsRejectedWithoutQuerying(String code) {
            Result<Boolean> result = service.execute(new ExistsPermissionByCodeCommand(code));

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
            when(permissionRepository.existsByCode(CODE)).thenThrow(timeout);

            assertThatThrownBy(() -> service.execute(new ExistsPermissionByCodeCommand(CODE))).isSameAs(timeout);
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
            Method execute = ExistsPermissionByCodeService.class.getMethod("execute", ExistsPermissionByCodeCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isFalse();
        }
    }
}