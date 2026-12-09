package br.com.anderson.chat.modules.identity.application.services.permission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.anderson.chat.modules.identity.application.commands.permission.CreatePermissionCommand;
import br.com.anderson.chat.modules.identity.application.dto.permission.request.CreatePermissionDTO;
import br.com.anderson.chat.modules.identity.domain.entity.PermissionEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.PermissionRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class CreatePermissionServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-08T15:00:00.123456Z");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);
    private static final UUID ADMIN_ID = UUID.fromString("0198f3a2-0000-7000-8000-0000000000aa");

    @Mock
    private PermissionRepository permissionRepository;

    private Clock clock;

    private CreatePermissionService service;

    @BeforeEach
    void setUp() {
        clock = spy(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        service = new CreatePermissionService(permissionRepository, clock);
    }

    private static CreatePermissionDTO dto(String code, String name, String description, Integer displayOrder, String iconKey) {
        return new CreatePermissionDTO(code, name, description, displayOrder, iconKey);
    }

    private static CreatePermissionDTO validDto() {
        return dto("report:read", "Read reports", "Allows reading reports", 5, null);
    }

    private static CreatePermissionCommand command(CreatePermissionDTO dto) {
        return new CreatePermissionCommand(dto, ADMIN_ID);
    }

    private void insertReturnsWhatItReceives() {
        when(permissionRepository.insert(any(PermissionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private PermissionEntity captureInserted() {
        ArgumentCaptor<PermissionEntity> captor = ArgumentCaptor.forClass(PermissionEntity.class);
        verify(permissionRepository, times(1)).insert(captor.capture());
        return captor.getValue();
    }

    @Nested
    class Success {

        @Test
        void returnsCreatedWithThePersistedPermission() {
            insertReturnsWhatItReceives();

            Result<PermissionEntity> result = service.execute(command(validDto()));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(201);
            assertThat(result.requireData()).isNotNull();
        }

        @Test
        void insertsAPermissionBuiltFromTheCommand() {
            insertReturnsWhatItReceives();

            service.execute(command(validDto()));

            PermissionEntity inserted = captureInserted();
            assertThat(inserted.getId()).isNotNull();
            assertThat(inserted.getCode()).isEqualTo("report:read");
            assertThat(inserted.getResource()).isEqualTo("report");
            assertThat(inserted.getAction()).isEqualTo("read");
            assertThat(inserted.getName()).isEqualTo("Read reports");
            assertThat(inserted.getDescription()).isEqualTo("Allows reading reports");
            assertThat(inserted.getDisplayOrder()).isEqualTo(5);
            assertThat(inserted.getCreatedBy()).isEqualTo(ADMIN_ID);
        }

        @Test
        void newPermissionsAreAlwaysActiveAndNeverSystem() {
            insertReturnsWhatItReceives();

            service.execute(command(validDto()));

            PermissionEntity inserted = captureInserted();
            assertThat(inserted.isActive()).isTrue();
            assertThat(inserted.isSystem()).isFalse();
            assertThat(inserted.getVersion()).isZero();
            assertThat(inserted.isDeleted()).isFalse();
        }

        @Test
        void normalizesValuesThroughTheEntity() {
            insertReturnsWhatItReceives();

            service.execute(command(dto("  Report:READ  ", "  Read reports  ", "   ", 0, null)));

            PermissionEntity inserted = captureInserted();
            assertThat(inserted.getCode()).isEqualTo("report:read");
            assertThat(inserted.getName()).isEqualTo("Read reports");
            assertThat(inserted.getDescription()).isNull();
        }

        @Test
        void usesTheInjectedClock() {
            insertReturnsWhatItReceives();

            service.execute(command(validDto()));

            PermissionEntity inserted = captureInserted();
            assertThat(inserted.getCreatedAt()).isEqualTo(NOW);
            assertThat(inserted.getUpdatedAt()).isEqualTo(NOW);
        }

        @Test
        void returnsTheInstanceGivenBackByTheRepository() {
            PermissionEntity persisted = PermissionEntity.create(UUID.randomUUID(), "report:read",
                    validDto().toDetails(), ADMIN_ID, NOW).requireData();
            when(permissionRepository.insert(any(PermissionEntity.class))).thenReturn(persisted);

            Result<PermissionEntity> result = service.execute(command(validDto()));

            assertThat(result.requireData()).isSameAs(persisted);
        }

        @Test
        void generatesANewIdOnEveryExecution() {
            insertReturnsWhatItReceives();
            ArgumentCaptor<PermissionEntity> captor = ArgumentCaptor.forClass(PermissionEntity.class);

            service.execute(command(validDto()));
            service.execute(command(dto("report:write", "Write reports", null, 1, null)));

            verify(permissionRepository, times(2)).insert(captor.capture());
            assertThat(captor.getAllValues().get(0).getId()).isNotEqualTo(captor.getAllValues().get(1).getId());
        }

        @Test
        void readsTheClockBeforeInsertingAndDoesNothingElse() {
            insertReturnsWhatItReceives();

            service.execute(command(validDto()));

            InOrder order = inOrder(clock, permissionRepository);
            order.verify(clock, atLeastOnce()).instant();
            order.verify(permissionRepository).insert(any(PermissionEntity.class));
            verifyNoMoreInteractions(permissionRepository);
        }
    }

    @Nested
    class DomainValidation {

        @ParameterizedTest
        @ValueSource(strings = {"report", "report:", ":read", "report read"})
        void invalidCodeIsRejectedWithoutInserting(String code) {
            Result<PermissionEntity> result = service.execute(command(dto(code, "Name", null, 0, null)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("code");
            verifyNoInteractions(permissionRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        void blankNameIsRejectedWithoutInserting(String name) {
            Result<PermissionEntity> result = service.execute(command(dto("report:read", name, null, 0, null)));

            assertThat(result.isFailure()).isTrue();
            assertThat(result.getValidationErrors()).containsKey("name");
            verifyNoInteractions(permissionRepository);
        }

        @Test
        void tooLongNameIsRejectedWithoutInserting() {
            String name = "n".repeat(PermissionEntity.NAME_MAX_LENGTH + 1);

            Result<PermissionEntity> result = service.execute(command(dto("report:read", name, null, 0, null)));

            assertThat(result.getValidationErrors()).containsKey("name");
            verifyNoInteractions(permissionRepository);
        }

        @Test
        void negativeDisplayOrderIsRejectedWithoutInserting() {
            Result<PermissionEntity> result = service.execute(command(dto("report:read", "Name", null, -1, null)));

            assertThat(result.getValidationErrors()).containsKey("displayOrder");
            verifyNoInteractions(permissionRepository);
        }

        @Test
        void reportsEveryInvalidFieldAtOnce() {
            Result<PermissionEntity> result = service.execute(command(dto("bad code", "", null, -1, null)));

            assertThat(result.getValidationErrors()).containsKeys("code", "name", "displayOrder");
            verifyNoInteractions(permissionRepository);
        }
    }

    @Nested
    class RepositoryFailure {

        @Test
        void duplicateCodePropagatesUnchanged() {
            DuplicateKeyException duplicate = new DuplicateKeyException("uq_permissions_code");
            when(permissionRepository.insert(any(PermissionEntity.class))).thenThrow(duplicate);

            assertThatThrownBy(() -> service.execute(command(validDto())))
                    .isSameAs(duplicate)
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void foreignKeyViolationPropagatesUnchanged() {
            DataIntegrityViolationException fk = new DataIntegrityViolationException("fk_permissions_created_by");
            when(permissionRepository.insert(any(PermissionEntity.class))).thenThrow(fk);

            assertThatThrownBy(() -> service.execute(command(validDto()))).isSameAs(fk);
        }

        @Test
        void unexpectedExceptionsAreNotWrapped() {
            IllegalStateException boom = new IllegalStateException("boom");
            when(permissionRepository.insert(any(PermissionEntity.class))).thenThrow(boom);

            assertThatThrownBy(() -> service.execute(command(validDto())))
                    .isExactlyInstanceOf(IllegalStateException.class)
                    .isSameAs(boom)
                    .hasNoCause();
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
        void executeIsTransactionalAndWritable() throws NoSuchMethodException {
            Method execute = CreatePermissionService.class.getMethod("execute", CreatePermissionCommand.class);

            assertThat(execute.isAnnotationPresent(ResultTransaction.class)).isTrue();
            assertThat(execute.getAnnotation(ResultTransaction.class).readOnly()).isFalse();
        }
    }
}